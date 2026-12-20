package edu.mlia.mvc;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:mvc_test")
@AutoConfigureMockMvc
class MvcTest {
    @Autowired MockMvc mvc;

    @Test
    void validatesAndDisplaysDirectoryUser() throws Exception {
        mvc.perform(get("/users/new")).andExpect(status().isOk());
        mvc.perform(post("/users/new").param("name","").param("username","bad").param("email","invalid"))
                .andExpect(view().name("user-form")).andExpect(model().attributeHasFieldErrors("form","email","name"));
        mvc.perform(post("/users/new").param("name","Salma").param("username","salma").param("email","salma@example.test"))
                .andExpect(redirectedUrl("/users"));
        mvc.perform(get("/users")).andExpect(content().string(containsString("salma@example.test")));
    }

    @Test
    void loansAndReturnsBookThenFiltersByAvailability() throws Exception {
        mvc.perform(get("/bibliotheque")).andExpect(status().isOk());
        mvc.perform(get("/bibliotheque/auteurs/new")).andExpect(status().isOk());
        String author = mvc.perform(post("/bibliotheque/auteurs/new").param("nom","Leïla").param("nationalite","Maroc"))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        String authorId = author.substring(author.lastIndexOf('/') + 1);
        String book = mvc.perform(post("/bibliotheque/livres/new").param("auteur", authorId).param("titre","Base Java")
                        .param("isbn","9780000000001").param("categorie","Informatique").param("dateParution","2025-01-01"))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        mvc.perform(get(book)).andExpect(content().string(containsString("Base Java")));
        String bookId = book.substring(book.lastIndexOf('/') + 1);
        String loan = mvc.perform(post("/bibliotheque/emprunts/new").param("livre",bookId)
                        .param("dateEmprunt","2026-01-01").param("dateRetourPrevue","2026-01-14"))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        mvc.perform(get(loan)).andExpect(content().string(containsString("EN_RETARD")));
        mvc.perform(post(loan + "/edit").param("livre",bookId).param("dateEmprunt","2026-01-01")
                        .param("dateRetourPrevue","2026-01-14").param("dateRetourReelle","2026-01-16"))
                .andExpect(redirectedUrl(loan));
        mvc.perform(get("/bibliotheque").param("disponible","true").param("categorie","Informatique"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Base Java")));
    }
}
