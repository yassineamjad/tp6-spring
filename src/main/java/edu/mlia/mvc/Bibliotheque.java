package edu.mlia.mvc;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.format.annotation.DateTimeFormat;
import static org.springframework.format.annotation.DateTimeFormat.ISO.DATE;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
class Bibliotheque {
    record AuteurForm(String nom, String nationalite) {}
    record LivreForm(String titre, String isbn, String categorie, @DateTimeFormat(iso = DATE) LocalDate dateParution, long auteur) {}
    record EmpruntForm(long livre, @DateTimeFormat(iso = DATE) LocalDate dateEmprunt,
                       @DateTimeFormat(iso = DATE) LocalDate dateRetourPrevue,
                       @DateTimeFormat(iso = DATE) LocalDate dateRetourReelle) {}
    record LivreVue(Long id, String titre, String isbn, String categorie, LocalDate date, String auteur,
                    Long auteurId, boolean disponible) {}
    record EmpruntVue(Long id, Long livreId, String titre, LocalDate debut, LocalDate prevue,
                      LocalDate retour, String statut) {}
    record Tableau(long livres, long disponibles, long emprunts, double tauxRetard,
                   Map<YearMonth, Long> parMois, Map<String, Long> parAuteur) {}

    private final EntityManager em;
    Bibliotheque(EntityManager em) { this.em = em; }

    List<Auteur> auteurs() {
        return em.createQuery("from Auteur order by nom", Auteur.class).getResultList();
    }

    List<LivreVue> livres(String categorie, Long auteur, Boolean disponible) {
        var query = em.createQuery("""
                select l from Livre l join fetch l.auteur a
                where (:categorie is null or lower(l.categorie) = lower(:categorie))
                  and (:auteur is null or a.id = :auteur)
                  and (:disponible is null or l.disponible = :disponible)
                order by l.titre
                """, Livre.class).setParameter("categorie", blankToNull(categorie))
                .setParameter("auteur", auteur).setParameter("disponible", disponible);
        return query.getResultList().stream().map(this::vue).toList();
    }

    LivreVue livre(long id) { return vue(require(Livre.class, id)); }
    Auteur auteur(long id) { return require(Auteur.class, id); }

    List<EmpruntVue> emprunts(String statut, LocalDate depuis, LocalDate jusque) {
        return allLoans().stream().map(this::vue)
                .filter(row -> statut == null || statut.isBlank() || row.statut().equals(statut))
                .filter(row -> depuis == null || !row.debut().isBefore(depuis))
                .filter(row -> jusque == null || !row.debut().isAfter(jusque)).toList();
    }

    EmpruntVue emprunt(long id) { return vue(require(Emprunt.class, id)); }

    Tableau dashboard() {
        long total = em.createQuery("select count(l) from Livre l", Long.class).getSingleResult();
        long available = em.createQuery("select count(l) from Livre l where l.disponible", Long.class).getSingleResult();
        List<Emprunt> loans = allLoans();
        long returns = loans.stream().filter(row -> row.dateRetourReelle != null).count();
        long late = loans.stream().filter(row -> row.dateRetourReelle != null
                && row.dateRetourReelle.isAfter(row.dateRetourPrevue)).count();
        return new Tableau(total, available, loans.size(), returns == 0 ? 0 : late * 100.0 / returns,
                counts(loans, row -> YearMonth.from(row.dateEmprunt)), counts(loans, row -> row.livre.auteur.nom));
    }

    @Transactional
    long saveAuthor(Long id, AuteurForm form) {
        var author = id == null ? new Auteur() : require(Auteur.class, id);
        author.nom = required(form.nom()); author.nationalite = required(form.nationalite());
        if (id == null) em.persist(author);
        return author.id;
    }

    @Transactional
    long saveBook(Long id, LivreForm form) {
        var book = id == null ? new Livre() : require(Livre.class, id);
        book.titre = required(form.titre()); book.isbn = required(form.isbn());
        book.categorie = required(form.categorie()); book.dateParution = java.util.Objects.requireNonNull(form.dateParution());
        book.auteur = require(Auteur.class, form.auteur());
        if (id == null) em.persist(book);
        return book.id;
    }

    @Transactional
    long saveLoan(Long id, EmpruntForm form) {
        if (form.dateRetourPrevue().isBefore(form.dateEmprunt()) || form.dateRetourReelle() != null
                && form.dateRetourReelle().isBefore(form.dateEmprunt())) {
            throw new IllegalArgumentException("Les dates de retour doivent suivre la date d’emprunt.");
        }
        var book = em.find(Livre.class, form.livre(), LockModeType.PESSIMISTIC_WRITE);
        if (book == null) throw missing();
        var loan = id == null ? new Emprunt() : require(Emprunt.class, id);
        if (id != null && !em.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(loan.livre).equals(book.id)) {
            throw new IllegalArgumentException("Un emprunt existant reste associé au même livre.");
        }
        if (form.dateRetourReelle() == null) {
            var open = em.createQuery("""
                    select count(e) from Emprunt e where e.livre.id = :book
                    and e.dateRetourReelle is null and (:id is null or e.id <> :id)
                    """, Long.class).setParameter("book", book.id).setParameter("id", id).getSingleResult();
            if (open > 0) throw new IllegalArgumentException("Ce livre est déjà emprunté.");
        }
        loan.livre = book;
        loan.dateEmprunt = form.dateEmprunt();
        loan.dateRetourPrevue = form.dateRetourPrevue();
        loan.dateRetourReelle = form.dateRetourReelle();
        if (id == null) em.persist(loan);
        em.flush();
        refreshAvailability(book);
        return loan.id;
    }

    @Transactional
    void deleteAuthor(long id) { em.remove(require(Auteur.class, id)); }

    @Transactional
    void deleteBook(long id) { em.remove(require(Livre.class, id)); }

    @Transactional
    void deleteLoan(long id) {
        var loan = require(Emprunt.class, id);
        long bookId = (Long) em.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(loan.livre);
        var book = em.find(Livre.class, bookId, LockModeType.PESSIMISTIC_WRITE);
        em.remove(loan);
        em.flush();
        refreshAvailability(book);
    }

    private void refreshAvailability(Livre book) {
        book.disponible = em.createQuery("""
                select count(e) from Emprunt e where e.livre.id = :book and e.dateRetourReelle is null
                """, Long.class).setParameter("book", book.id).getSingleResult() == 0;
    }

    private List<Emprunt> allLoans() {
        return em.createQuery("from Emprunt e join fetch e.livre l join fetch l.auteur order by e.dateEmprunt desc", Emprunt.class)
                .getResultList();
    }

    private LivreVue vue(Livre value) {
        return new LivreVue(value.id, value.titre, value.isbn, value.categorie, value.dateParution,
                value.auteur.getNom(), value.auteur.getId(), value.disponible);
    }

    private EmpruntVue vue(Emprunt value) {
        var livre = value.livre;
        return new EmpruntVue(value.id, livre.getId(), livre.getTitre(), value.dateEmprunt,
                value.dateRetourPrevue, value.dateRetourReelle, value.statut(LocalDate.now()));
    }

    private <T> T require(Class<T> type, long id) {
        var result = em.find(type, id);
        if (result == null) throw missing();
        return result;
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static String required(String value) {
        String text = blankToNull(value);
        if (text == null) throw new IllegalArgumentException("Les champs marqués sont obligatoires.");
        return text;
    }

    private static <K extends Comparable<? super K>> Map<K,Long> counts(
            List<Emprunt> loans, Function<Emprunt,K> classify) {
        return loans.stream().collect(Collectors.groupingBy(classify, TreeMap::new, Collectors.counting()));
    }
}
