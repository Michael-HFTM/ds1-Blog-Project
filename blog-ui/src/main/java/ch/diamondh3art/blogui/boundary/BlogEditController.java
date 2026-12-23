package ch.diamondh3art.blogui.boundary;

import ch.diamondh3art.blogui.control.ApiError;
import ch.diamondh3art.blogui.control.BackendException;
import ch.diamondh3art.blogui.control.Blog;
import ch.diamondh3art.blogui.control.BlogApiClient;
import ch.diamondh3art.blogui.control.BlogDetail;
import ch.diamondh3art.blogui.control.BlogNotFoundException;
import ch.diamondh3art.blogui.security.BlogPermissions;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Set;

/**
 * Pages for writing: create, edit and delete a blog. All need a login (SecurityConfig), the
 * backend decides with the relayed token whether the user may do it.
 * <p>
 * Post/Redirect/Get: after a successful write the browser is redirected and the result is shown
 * as flash message, so a reload does not send the form again. Errors of the form stay on the
 * form page, refusals of the backend (403, 404) are shown as flash message on the next page.
 */
@Controller
public class BlogEditController {

    static final String FLASH_SUCCESS = "flashSuccess";
    static final String FLASH_ERROR = "flashError";

    private static final String FORM_VIEW = "blogs/form";
    private static final Set<String> FORM_FIELDS = Set.of("title", "content");

    private final BlogApiClient blogApiClient;

    public BlogEditController(BlogApiClient blogApiClient) {
        this.blogApiClient = blogApiClient;
    }

    @GetMapping("/blogs/new")
    public String newForm(Model model) {
        model.addAttribute("blogForm", new BlogForm());
        return FORM_VIEW;
    }

    @PostMapping("/blogs/new")
    public String create(@Valid @ModelAttribute("blogForm") BlogForm blogForm, BindingResult bindingResult,
                         RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return FORM_VIEW;
        }
        try {
            Blog created = blogApiClient.create(blogForm.getTitle(), blogForm.getContent());
            redirectAttributes.addFlashAttribute(FLASH_SUCCESS, "Blog „" + created.title() + "“ erstellt.");
            return "redirect:/blogs/" + created.id();
        } catch (BackendException backendError) {
            return handleWriteError(backendError, bindingResult, redirectAttributes, "redirect:/");
        }
    }

    @GetMapping("/blogs/{id:\\d+}/edit")
    public String editForm(@PathVariable long id, Model model, Authentication authentication,
                           RedirectAttributes redirectAttributes) {
        BlogDetail blog = blogApiClient.get(id);
        // a direct link to the form of a foreign blog: say so now instead of after typing
        if (!BlogPermissions.canEdit(authentication, blog.author())) {
            redirectAttributes.addFlashAttribute(FLASH_ERROR, "Du darfst nur deine eigenen Blogs bearbeiten.");
            return "redirect:/blogs/" + id;
        }
        model.addAttribute("blogForm", new BlogForm(blog.title(), blog.content()));
        model.addAttribute("blogId", id);
        return FORM_VIEW;
    }

    @PostMapping("/blogs/{id:\\d+}/edit")
    public String update(@PathVariable long id, @Valid @ModelAttribute("blogForm") BlogForm blogForm,
                         BindingResult bindingResult, Model model, RedirectAttributes redirectAttributes) {
        model.addAttribute("blogId", id);
        if (bindingResult.hasErrors()) {
            return FORM_VIEW;
        }
        try {
            blogApiClient.update(id, blogForm.getTitle(), blogForm.getContent());
            redirectAttributes.addFlashAttribute(FLASH_SUCCESS, "Änderungen gespeichert.");
            return "redirect:/blogs/" + id;
        } catch (BackendException backendError) {
            return handleWriteError(backendError, bindingResult, redirectAttributes, "redirect:/blogs/" + id);
        }
    }

    @PostMapping("/blogs/{id:\\d+}/delete")
    public String delete(@PathVariable long id, RedirectAttributes redirectAttributes) {
        try {
            blogApiClient.delete(id);
            redirectAttributes.addFlashAttribute(FLASH_SUCCESS, "Blog gelöscht.");
            return "redirect:/";
        } catch (BlogNotFoundException notFound) {
            redirectAttributes.addFlashAttribute(FLASH_ERROR, "Diesen Blog gibt es nicht mehr.");
            return "redirect:/";
        } catch (BackendException backendError) {
            redirectAttributes.addFlashAttribute(FLASH_ERROR, refusalMessage(backendError));
            return "redirect:/blogs/" + id;
        }
    }

    /**
     * Violations go back to the form at their field; a refusal (403, 404, ...) is reported on the
     * page the user is sent to.
     */
    private static String handleWriteError(BackendException backendError, BindingResult bindingResult,
                                           RedirectAttributes redirectAttributes, String redirectOnRefusal) {
        if (backendError.isValidationError()) {
            for (ApiError.Violation violation : backendError.getViolations()) {
                if (FORM_FIELDS.contains(violation.field())) {
                    bindingResult.rejectValue(violation.field(), "backend", violation.message());
                } else {
                    bindingResult.reject("backend", violation.message());
                }
            }
            return FORM_VIEW;
        }
        if (backendError instanceof BlogNotFoundException) {
            redirectAttributes.addFlashAttribute(FLASH_ERROR, "Diesen Blog gibt es nicht mehr.");
            return "redirect:/";
        }
        redirectAttributes.addFlashAttribute(FLASH_ERROR, refusalMessage(backendError));
        return redirectOnRefusal;
    }

    private static String refusalMessage(BackendException backendError) {
        if (backendError.getStatus().isSameCodeAs(HttpStatus.FORBIDDEN)) {
            return "Keine Berechtigung: " + backendError.getMessage();
        }
        if (backendError.getStatus().isSameCodeAs(HttpStatus.UNAUTHORIZED)) {
            return "Bitte erneut anmelden.";
        }
        return "Das hat nicht geklappt: " + backendError.getMessage();
    }
}
