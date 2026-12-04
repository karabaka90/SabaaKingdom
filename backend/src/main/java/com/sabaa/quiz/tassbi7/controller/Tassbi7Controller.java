package com.sabaa.quiz.tassbi7.controller;

import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.CountsResponse;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.CreateGroupRequest;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.GroupResponse;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.JoinGroupRequest;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.MembersResponse;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.SessionResponse;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.SharingRequest;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.SyncRequest;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.SyncResponse;
import com.sabaa.quiz.tassbi7.security.Tassbi7AccessFilter;
import com.sabaa.quiz.tassbi7.security.Tassbi7SessionService;
import com.sabaa.quiz.tassbi7.service.Tassbi7GroupService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * API TASSBI7. Seule la route {@code POST /session} est publique ; l'identité de l'appelant est toujours
 * lue dans l'attribut posé par {@link Tassbi7AccessFilter} après vérification de la signature du cookie.
 * Aucun identifiant de membre ou de session n'est accepté depuis le client.
 */
@RestController
@RequestMapping(value = "/api/tassbi7", produces = MediaType.APPLICATION_JSON_VALUE)
public class Tassbi7Controller {

    private final Tassbi7SessionService sessions;
    private final Tassbi7GroupService service;

    public Tassbi7Controller(Tassbi7SessionService sessions, Tassbi7GroupService service) {
        this.sessions = sessions;
        this.service = service;
    }

    /** Crée (ou prolonge) la session anonyme. Appelée uniquement avant une fonction collective. */
    @PostMapping("/session")
    public SessionResponse session(HttpServletRequest req, HttpServletResponse res) {
        Object existing = req.getAttribute(Tassbi7AccessFilter.SESSION_ATTRIBUTE);
        if (existing == null) {
            String token = sessions.issue();
            res.addHeader(HttpHeaders.SET_COOKIE, sessions.cookie(token).toString());
            return new SessionResponse(sessions.verify(token).orElseThrow().expiresAt());
        }
        return new SessionResponse(null);
    }

    @PostMapping("/groups")
    @ResponseStatus(HttpStatus.CREATED)
    public GroupResponse create(HttpServletRequest req, @Valid @RequestBody CreateGroupRequest body) {
        return service.createGroup(sid(req), body);
    }

    @PostMapping("/groups/join")
    public GroupResponse join(HttpServletRequest req, @Valid @RequestBody JoinGroupRequest body) {
        return service.join(sid(req), body);
    }

    @GetMapping("/groups/{id}/members")
    public MembersResponse members(HttpServletRequest req, @PathVariable("id") String id) {
        return service.listMembers(sid(req), id);
    }

    @GetMapping("/groups/{id}/counts")
    public CountsResponse counts(HttpServletRequest req, @PathVariable("id") String id) {
        return service.getCounts(sid(req), id);
    }

    @PutMapping("/groups/{id}/membership")
    public ResponseEntity<Void> sharing(HttpServletRequest req, @PathVariable("id") String id, @Valid @RequestBody SharingRequest body) {
        service.setSharing(sid(req), id, body);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/groups/{id}/membership")
    public ResponseEntity<Void> leave(HttpServletRequest req, @PathVariable("id") String id) {
        service.leave(sid(req), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/counts/sync")
    public SyncResponse sync(HttpServletRequest req, @Valid @RequestBody SyncRequest body) {
        return service.sync(sid(req), body);
    }

    @DeleteMapping("/me/counts")
    public Map<String, Integer> deleteMyCounts(HttpServletRequest req) {
        return Map.of("deleted", service.deleteMyCounts(sid(req)));
    }

    private static String sid(HttpServletRequest req) {
        Object sid = req.getAttribute(Tassbi7AccessFilter.SESSION_ATTRIBUTE);
        if (!(sid instanceof String s)) {
            throw new com.sabaa.quiz.tassbi7.Tassbi7Exception(HttpStatus.UNAUTHORIZED, "SESSION_REQUIRED");
        }
        return s;
    }
}
