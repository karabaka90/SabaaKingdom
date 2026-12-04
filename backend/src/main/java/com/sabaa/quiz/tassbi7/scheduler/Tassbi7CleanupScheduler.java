package com.sabaa.quiz.tassbi7.scheduler;

import com.sabaa.quiz.tassbi7.service.Tassbi7GroupService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Nettoyage horaire : les groupes ont des fuseaux différents, donc « minuit » tombe à des heures différentes
 * (y compris :30 pour certains fuseaux). Les lectures excluent de toute façon les jours révolus ;
 * ce job ne fait que libérer l'espace. Idempotent, limité aux tables TASSBI7.
 */
@Component
public class Tassbi7CleanupScheduler {

    private static final Logger log = LoggerFactory.getLogger(Tassbi7CleanupScheduler.class);

    private final Tassbi7GroupService service;

    public Tassbi7CleanupScheduler(Tassbi7GroupService service) {
        this.service = service;
    }

    @Scheduled(cron = "${app.tassbi7.cleanup-cron:0 5 * * * *}", zone = "UTC")
    public void purge() {
        try {
            var r = service.purgeExpired();
            if (r.expiredCounts() > 0 || r.expiredGroups() > 0) {
                log.info("TASSBI7 nettoyage : {} compteur(s) expiré(s), {} groupe(s) inactif(s) supprimé(s)",
                        r.expiredCounts(), r.expiredGroups());
            }
        } catch (RuntimeException e) {
            log.warn("TASSBI7 nettoyage échoué : {}", e.getClass().getSimpleName());
        }
    }
}
