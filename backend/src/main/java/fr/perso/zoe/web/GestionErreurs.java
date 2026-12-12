package fr.perso.zoe.web;

import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Renvoie les erreurs métier (ResponseStatusException : 400, 404, 409…) en JSON « problem detail » directement,
 * avec le message dans {@code detail} (lu par l'écran). Sans cela, Spring passe par la page d'erreur {@code /error},
 * que la configuration de sécurité refuse : toute erreur arrivait en 403 sans message.
 */
@RestControllerAdvice
public class GestionErreurs extends ResponseEntityExceptionHandler {
}
