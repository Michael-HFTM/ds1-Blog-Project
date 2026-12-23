package ch.diamondh3art.blogui.boundary;

import ch.diamondh3art.blogui.control.BackendException;
import ch.diamondh3art.blogui.control.BlogNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.servlet.ModelAndView;

/**
 * Turns failures of the backend into readable pages instead of Spring's whitelabel page. Pages
 * that can show an error inline (search, forms) catch it themselves; this is the fallback.
 */
@ControllerAdvice
public class ErrorPageAdvice {

    private static final Logger LOG = LoggerFactory.getLogger(ErrorPageAdvice.class);

    @ExceptionHandler(BlogNotFoundException.class)
    public ModelAndView notFound(BlogNotFoundException notFound) {
        ModelAndView page = new ModelAndView("error/404", HttpStatus.NOT_FOUND);
        page.addObject("message", "Diesen Blog gibt es nicht (mehr).");
        return page;
    }

    @ExceptionHandler(ResourceAccessException.class)
    public ModelAndView unreachable(ResourceAccessException unreachable) {
        LOG.warn("Backend not reachable: {}", unreachable.getMessage());
        ModelAndView page = new ModelAndView("error/backend", HttpStatus.SERVICE_UNAVAILABLE);
        page.addObject("message", "Die Blog-API ist gerade nicht erreichbar. Bitte später nochmals versuchen.");
        return page;
    }

    /**
     * The stored token could not be renewed, e.g. because the Keycloak session ended. A new login
     * gets a fresh one; Keycloak sends the user straight back if its session still runs.
     */
    @ExceptionHandler(OAuth2AuthorizationException.class)
    public String tokenExpired(OAuth2AuthorizationException expired) {
        LOG.info("Access token could not be renewed: {}", expired.getError().getErrorCode());
        return "redirect:/oauth2/authorization/keycloak";
    }

    @ExceptionHandler(BackendException.class)
    public ModelAndView backendError(BackendException backendError) {
        LOG.warn("Backend answered {}: {}", backendError.getStatus().value(), backendError.getMessage());
        ModelAndView page = new ModelAndView("error/backend", HttpStatus.BAD_GATEWAY);
        page.addObject("message", backendError.getMessage());
        return page;
    }
}
