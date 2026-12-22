package com.changban;

import com.changban.common.config.DataInitializer;
import com.changban.user.entity.User;
import com.changban.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ChangbanApplicationTests {

    @Test
    void demoSeederIsOffByDefault(@Autowired ApplicationContext context) {
        assertEquals(0, context.getBeanNamesForType(DataInitializer.class).length);
    }

    @Test
    @Transactional
    void demoSeedingIsRepeatableOnAnEmptyDatabase(@Autowired ApplicationContext context,
                                                   @Autowired EntityManager em) throws Exception {
        var seeder = context.getAutowireCapableBeanFactory().createBean(DataInitializer.class);
        seeder.run();
        seeder.run();
        em.flush();
        assertEquals(8L, count(em, "User"));
        assertEquals(3L, count(em, "FamilyBind"));
        assertEquals(24L, count(em, "HealthRecord"));
        assertEquals(4L, count(em, "Reminder"));
        assertEquals(2L, count(em, "DailySafeLog"));
        assertEquals(2L, count(em, "HelpLog"));
        assertEquals(3L, count(em, "ImportantDate"));
        assertEquals(3L, count(em, "FamilyMessage"));
        assertEquals(8L, count(em, "ExerciseLog"));
        assertEquals(7L, count(em, "WeightLog"));
        assertEquals(7L, count(em, "SleepLog"));
        assertEquals(7L, count(em, "Spo2Log"));
    }

    @Test
    @Transactional
    void demoSeedingSkipsAnExistingAccount(@Autowired ApplicationContext context,
                                            @Autowired UserRepository users,
                                            @Autowired EntityManager em) throws Exception {
        User existing = new User();
        existing.setUsername("existing-test-account");
        existing.setName("已有账号");
        existing.setRole("ROLE_ELDER");
        existing.setPhone("00000000001");
        existing.setPassword("unusable-test-password");
        users.saveAndFlush(existing);
        context.getAutowireCapableBeanFactory().createBean(DataInitializer.class).run();
        assertEquals(1L, users.count());
        assertEquals(0L, count(em, "HealthRecord"));
        assertEquals(0L, count(em, "FamilyBind"));
        assertEquals(0L, count(em, "Reminder"));
    }

    private long count(EntityManager em, String entity) {
        return em.createQuery("select count(x) from " + entity + " x", Long.class).getSingleResult();
    }

    @Test
    void missingPublicAssetsAndPrivateDataKeepDistinctStatuses(@Autowired TestRestTemplate http) {
        assertEquals(HttpStatus.NOT_FOUND, http.getForEntity("/assets/missing.js", String.class).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, http.getForEntity("/api/family/elders", String.class).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, http.getForEntity("/error", String.class).getStatusCode());
    }

}
