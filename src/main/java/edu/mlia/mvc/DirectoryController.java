package edu.mlia.mvc;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/users")
class DirectoryController {
    record Form(@NotBlank @Size(max = 100) String name, @NotBlank @Size(max = 80) String username,
                @NotBlank @Email @Size(max = 254) String email) {}
    record Item(Long id, String name, String username, String email) {}

    private final DirectoryRepository users;

    DirectoryController(DirectoryRepository users) { this.users = users; }

    @GetMapping
    String index(Model model) {
        model.addAttribute("users", users.findAll(Sort.by("name"))
                .stream().map(value -> new Item(value.id, value.name, value.username, value.email)).toList());
        return "user-list";
    }

    @GetMapping("/new")
    String newUser(Model model) {
        model.addAttribute("form", new Form("", "", ""));
        return "user-form";
    }

    @GetMapping("/{id}/edit")
    String edit(@PathVariable long id, Model model) {
        var user = require(id);
        model.addAttribute("id", id);
        model.addAttribute("form", new Form(user.name, user.username, user.email));
        return "user-form";
    }

    @PostMapping({"/new", "/{id}/edit"})
    String save(@PathVariable(required = false) Long id, @Valid @ModelAttribute("form") Form form,
                BindingResult errors, Model model) {
        model.addAttribute("id", id);
        if (errors.hasErrors()) return "user-form";
        var user = id == null ? new DirectoryUser() : require(id);
        user.name = form.name().strip();
        user.username = form.username().strip();
        user.email = form.email().strip().toLowerCase(java.util.Locale.ROOT);
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException duplicate) {
            errors.reject("duplicate", "Cette adresse ou cet identifiant existe déjà.");
            return "user-form";
        }
        return "redirect:/users";
    }

    @PostMapping("/{id}/delete")
    String delete(@PathVariable long id) {
        users.delete(require(id));
        return "redirect:/users";
    }

    private DirectoryUser require(long id) {
        return users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
