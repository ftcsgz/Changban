package com.changban.realtime.service;

import com.fasterxml.jackson.annotation.JsonInclude;

/** A minimal refresh signal. The other party on a binding is routing information only. */
public record FamilyChange(Notice notice, Long bindingFamilyId) {

    public record Notice(String type, Long elderId, Long actorId,
                  @JsonInclude(JsonInclude.Include.NON_NULL) String action) {
    }

    public static FamilyChange care(String type, Long elderId, Long actorId, String action) {
        return new FamilyChange(new Notice(type, elderId, actorId, action), null);
    }

    public static FamilyChange binding(Long elderId, Long familyId, Long actorId, String action) {
        return new FamilyChange(new Notice("binding", elderId, actorId, action), familyId);
    }
}
