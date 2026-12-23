package ch.diamondh3art.blogui.boundary;

import ch.diamondh3art.blogui.control.BackendException;
import ch.diamondh3art.blogui.control.BlogNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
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

    @ExceptionHandler(BackendException.class)
    public ModelAndView backendError(BackendException backendError) {
        LOG.warn("Backend answered {}: {}", backendError.getStatus().value(), backendError.getMessage());
        ModelAndView page = new ModelAndView("error/backend", HttpStatus.BAD_GATEWAY);
        page.addObject("message", backendError.getMessage());
        return page;
    }
}
