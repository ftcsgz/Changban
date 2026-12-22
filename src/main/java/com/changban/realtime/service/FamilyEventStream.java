package com.changban.realtime.service;

import com.changban.common.exception.UnauthorizedException;
import com.changban.family.repository.FamilyBindRepository;
import com.changban.notification.service.InboxService;
import jakarta.annotation.PostConstruct;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.concurrent.CustomizableThreadFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** In-memory refresh notifications for a single application instance. No message history or JWT is retained. */
@Service
public class FamilyEventStream {

    private static final int MAX_CLIENTS = 256;
    private static final int MAX_PER_USER = 8;
    private static final FamilyChange.Notice HEARTBEAT = new FamilyChange.Notice("heartbeat", null, null, null);

    private final FamilyBindRepository bindings;
    private final List<Client> clients = new CopyOnWriteArrayList<>();
    private final ScheduledExecutorService timer =
            Executors.newSingleThreadScheduledExecutor(new CustomizableThreadFactory("family-heartbeat-"));
    private final ThreadPoolExecutor routing = workers("family-route-", 1);
    private final ThreadPoolExecutor writers = workers("family-send-", 4);

    public FamilyEventStream(FamilyBindRepository bindings) {
        this.bindings = bindings;
    }

    private static ThreadPoolExecutor workers(String name, int count) {
        return new ThreadPoolExecutor(count, count, 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(MAX_CLIENTS), new CustomizableThreadFactory(name));
    }

    @PostConstruct
    void start() {
        timer.scheduleWithFixedDelay(this::heartbeat, 15, 15, TimeUnit.SECONDS);
    }

    void heartbeat() {
        clients.forEach(client -> client.enqueue(HEARTBEAT));
    }

    public synchronized SseEmitter open(Long userId, long expiresAt) {
        long remaining = expiresAt - System.currentTimeMillis();
        if (userId == null || remaining <= 0) {
            throw new UnauthorizedException("请重新登录");
        }
        // A browser refresh can reconnect before the old socket fails its next heartbeat.
        List<Client> existing = clients.stream().filter(client -> client.userId.equals(userId)).toList();
        if (existing.size() >= MAX_PER_USER) {
            existing.get(0).finish();
        }
        if (clients.size() >= MAX_CLIENTS) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "实时连接较多，请稍后重试");
        }
        SseEmitter emitter = new SseEmitter(remaining);
        Client client = new Client(userId, expiresAt, emitter);
        emitter.onCompletion(client::remove);
        emitter.onError(error -> client.remove());
        emitter.onTimeout(client::finish);
        try {
            // Buffered by Spring until the MVC response handler is initialized.
            emitter.send(SseEmitter.event().data(new FamilyChange.Notice("ready", null, null, null)));
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "实时连接建立失败");
        }
        clients.add(client);
        return emitter;
    }

    public synchronized void revoke(Long userId) {
        clients.stream().filter(client -> client.userId.equals(userId)).toList().forEach(Client::finish);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void inboxChanged(InboxService.Changed event) {
        FamilyChange.Notice update = new FamilyChange.Notice("inbox", null, null, null);
        clients.stream().filter(c -> c.userId.equals(event.recipientId())).forEach(c -> c.enqueue(update));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void committed(FamilyChange event) {
        if (clients.isEmpty()) {
            return;
        }
        List<Client> connected = List.copyOf(clients);
        try {
            // No socket writes or queries on the transaction thread. Route in publication order.
            routing.execute(() -> route(event, connected));
        } catch (RejectedExecutionException overloaded) {
            // Reconnect and read fresh state instead of accumulating unbounded stale work.
            connected.forEach(Client::stopAfterWrite);
        }
    }

    private void route(FamilyChange event, List<Client> connected) {
        FamilyChange.Notice notice = event.notice();
        Set<Long> recipients = new HashSet<>();
        recipients.add(notice.elderId());
        if (event.bindingFamilyId() != null) {
            recipients.add(event.bindingFamilyId());
        } else {
            try {
                bindings.findByElderIdAndStatus(notice.elderId(), "BOUND")
                        .forEach(bind -> recipients.add(bind.getFamilyId()));
            } catch (RuntimeException unavailable) {
                connected.forEach(Client::stopAfterWrite);
                return;
            }
        }
        for (Client client : connected) {
            if (recipients.contains(client.userId)) {
                client.enqueue(notice);
            }
        }
    }

    private final class Client {
        private final Long userId;
        private final long expiresAt;
        private final SseEmitter emitter;
        private final ArrayBlockingQueue<FamilyChange.Notice> queue = new ArrayBlockingQueue<>(32);
        private final AtomicBoolean writing = new AtomicBoolean();
        private volatile boolean closing;

        Client(Long userId, long expiresAt, SseEmitter emitter) {
            this.userId = userId;
            this.expiresAt = expiresAt;
            this.emitter = emitter;
        }

        void enqueue(FamilyChange.Notice notice) {
            if (!clients.contains(this) || closing) {
                return;
            }
            if (!queue.offer(notice)) {
                closing = true;
            }
            scheduleWrite();
        }

        void stopAfterWrite() {
            closing = true;
            scheduleWrite();
        }

        private void scheduleWrite() {
            if (writing.compareAndSet(false, true)) {
                try {
                    writers.execute(this::drain);
                } catch (RejectedExecutionException unavailable) {
                    finish();
                }
            }
        }

        private void drain() {
            try {
                FamilyChange.Notice next;
                while (!closing && clients.contains(this) && (next = queue.poll()) != null) {
                    if (System.currentTimeMillis() >= expiresAt) {
                        finish();
                        return;
                    }
                    if (next == HEARTBEAT) {
                        emitter.send(SseEmitter.event().comment("keep-alive"));
                        continue;
                    }
                    // A slow tab may still have messages queued when the relationship is revoked.
                    if (!"inbox".equals(next.type()) && !"binding".equals(next.type()) && !userId.equals(next.elderId())
                            && !bindings.existsByFamilyIdAndElderIdAndStatus(userId, next.elderId(), "BOUND")) {
                        continue;
                    }
                    if (clients.contains(this) && System.currentTimeMillis() < expiresAt) {
                        emitter.send(SseEmitter.event().data(next));
                    }
                }
                if (closing) {
                    finish();
                }
            } catch (IOException disconnected) {
                // Spring handles the servlet's async error dispatch after a failed write.
                remove();
            } catch (RuntimeException failed) {
                finish();
            } finally {
                writing.set(false);
                if (clients.contains(this) && (closing || !queue.isEmpty())) {
                    scheduleWrite();
                }
            }
        }

        void remove() {
            clients.remove(this);
            queue.clear();
        }

        void finish() {
            if (clients.remove(this)) {
                queue.clear();
                emitter.complete();
            }
        }
    }

    @EventListener(ContextClosedEvent.class)
    void shutdown() {
        timer.shutdownNow();
        routing.shutdownNow();
        clients.forEach(Client::finish);
        writers.shutdownNow();
    }
}
