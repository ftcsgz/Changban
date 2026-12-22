package com.changban.family.controller;

import com.changban.family.service.FamilyBindService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/family/bind")
public class FamilyBindController {

    private final FamilyBindService familyBindService;

    public FamilyBindController(FamilyBindService familyBindService) {
        this.familyBindService = familyBindService;
    }

    @PostMapping("/request")
    public Map<String, String> requestBind(@RequestBody Map<String, String> request) {
        return familyBindService.requestBind(request);
    }

    @PostMapping("/request-by-family")
    public Map<String, String> requestBindByFamily(@RequestBody Map<String, String> request) {
        return familyBindService.requestBind(request);
    }

    @PostMapping("/request-by-elder")
    public Map<String, String> requestBindByElder(@RequestBody Map<String, String> request) {
        return familyBindService.requestBindByElder(request);
    }

    @GetMapping("/pending/{elderId}")
    public List<Map<String, Object>> getPendingRequests(@PathVariable Long elderId) {
        return familyBindService.listPendingRequestsForElder(elderId);
    }

    @GetMapping("/my-families")
    public List<Map<String, Object>> getMyFamilies() {
        return familyBindService.listMyFamilies();
    }

    @GetMapping("/my-elders")
    public List<Map<String, Object>> getMyElders() {
        return familyBindService.listMyElders();
    }

    @GetMapping("/pending-for-family/{familyId}")
    public List<Map<String, Object>> getPendingRequestsForFamily(@PathVariable Long familyId) {
        return familyBindService.listPendingRequestsForFamily(familyId);
    }

    @GetMapping("/pending-for-elder")
    public List<Map<String, Object>> getPendingRequestsForElder() {
        return familyBindService.listPendingRequestsForCurrentElder();
    }

    @GetMapping("/pending-for-family")
    public List<Map<String, Object>> getPendingRequestsForFamilySimple() {
        return familyBindService.listPendingRequestsForCurrentFamily();
    }

    @GetMapping("/outgoing")
    public List<Map<String, Object>> outgoing() {
        return familyBindService.listOutgoing();
    }

    @DeleteMapping("/request/{requestId}")
    public Map<String, String> withdraw(@PathVariable Long requestId) {
        return familyBindService.withdraw(requestId);
    }

    @DeleteMapping("/member/{memberId}")
    public Map<String, String> unbind(@PathVariable Long memberId) {
        return familyBindService.unbind(memberId);
    }

    @PostMapping("/handle/{requestId}")
    public Map<String, String> handleRequest(
            @PathVariable Long requestId,
            @RequestBody Map<String, String> body) {
        return familyBindService.handleRequest(requestId, body);
    }
}
