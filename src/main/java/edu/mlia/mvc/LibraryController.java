package edu.mlia.mvc;

import java.time.LocalDate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/bibliotheque")
class LibraryController {
    private final Bibliotheque library;

    LibraryController(Bibliotheque library) { this.library = library; }

    @GetMapping
    String index(@RequestParam(required = false) String categorie, @RequestParam(required = false) Long auteur,
                 @RequestParam(required = false) Boolean disponible, @RequestParam(required = false) String statut,
                 @RequestParam(required = false) LocalDate depuis, @RequestParam(required = false) LocalDate jusque,
                 Model model) {
        model.addAttribute("filterCategory", categorie);
        model.addAttribute("filterAuthor", auteur);
        model.addAttribute("filterAvailable", disponible);
        model.addAttribute("filterStatus", statut);
        model.addAttribute("filterFrom", depuis);
        model.addAttribute("filterTo", jusque);
        model.addAttribute("books", library.livres(categorie, auteur, disponible));
        model.addAttribute("authors", library.auteurs());
        model.addAttribute("loans", library.emprunts(statut, depuis, jusque));
        model.addAttribute("stats", library.dashboard());
        return "library";
    }

    @GetMapping({"/{section}/new", "/{section}/{id}", "/{section}/{id}/edit"})
    String record(@PathVariable String section, @PathVariable(required = false) Long id,
                  jakarta.servlet.http.HttpServletRequest request, Model model) {
        model.addAttribute("editing", id == null || request.getRequestURI().endsWith("/edit"));
        return form(section, id, model);
    }

    @PostMapping({"/auteurs/new", "/auteurs/{id}/edit"})
    String saveAuthor(@PathVariable(required = false) Long id, @ModelAttribute Bibliotheque.AuteurForm form) {
        return "redirect:/bibliotheque/auteurs/" + library.saveAuthor(id, form);
    }

    @PostMapping({"/livres/new", "/livres/{id}/edit"})
    String saveBook(@PathVariable(required = false) Long id, @ModelAttribute Bibliotheque.LivreForm form) {
        return "redirect:/bibliotheque/livres/" + library.saveBook(id, form);
    }

    @PostMapping({"/emprunts/new", "/emprunts/{id}/edit"})
    String saveLoan(@PathVariable(required = false) Long id, @ModelAttribute Bibliotheque.EmpruntForm form) {
        return "redirect:/bibliotheque/emprunts/" + library.saveLoan(id, form);
    }

    @PostMapping("/{section}/{id}/delete")
    String delete(@PathVariable String section, @PathVariable long id) {
        switch (section) {
            case "auteurs" -> library.deleteAuthor(id);
            case "livres" -> library.deleteBook(id);
            case "emprunts" -> library.deleteLoan(id);
            default -> throw missing();
        }
        return "redirect:/bibliotheque";
    }

    @ExceptionHandler({IllegalArgumentException.class, DataIntegrityViolationException.class})
    String badForm(Exception error, org.springframework.web.servlet.mvc.support.RedirectAttributes flash) {
        flash.addFlashAttribute("error", error instanceof IllegalArgumentException
                ? error.getMessage() : "Enregistrement en double ou utilisé par une autre fiche.");
        return "redirect:/bibliotheque";
    }

    private String form(String section, Long id, Model model) {
        model.addAttribute("id", id);
        model.addAttribute("section", section);
        model.addAttribute("authors", library.auteurs());
        model.addAttribute("books", library.livres(null, null, null));
        switch (section) {
            case "auteurs" -> model.addAttribute("record", id == null ? null : library.auteur(id));
            case "livres" -> model.addAttribute("record", id == null ? null : library.livre(id));
            case "emprunts" -> model.addAttribute("record", id == null ? null : library.emprunt(id));
            default -> throw missing();
        }
        return "library-record";
    }

    private static org.springframework.web.server.ResponseStatusException missing() {
        return new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
    }
}
