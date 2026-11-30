package mg.udx.projet_gest.purchasing.quote;

import jakarta.validation.Valid;
import mg.udx.projet_gest.purchasing.quote.dto.QuoteDtos.Comparison;
import mg.udx.projet_gest.purchasing.quote.dto.QuoteDtos.OrderDto;
import mg.udx.projet_gest.purchasing.quote.dto.QuoteDtos.QuoteDto;
import mg.udx.projet_gest.purchasing.quote.dto.QuoteDtos.QuotePayload;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Devis et sélection du fournisseur — doc 05 §5.8. */
@RestController
@RequestMapping("/api/v1")
public class QuoteController {

    private final QuoteService quoteService;

    public QuoteController(QuoteService quoteService) {
        this.quoteService = quoteService;
    }

    @GetMapping("/purchase-requests/{requestId}/quotes")
    public List<QuoteDto> list(@PathVariable UUID requestId) {
        return quoteService.list(requestId);
    }

    @GetMapping("/purchase-requests/{requestId}/quotes/comparison")
    public Comparison comparison(@PathVariable UUID requestId) {
        return quoteService.comparison(requestId);
    }

    @PostMapping("/purchase-requests/{requestId}/quotes")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE','ADMINISTRATEUR')")
    @ResponseStatus(HttpStatus.CREATED)
    public QuoteDto create(@PathVariable UUID requestId, @Valid @RequestBody QuotePayload payload) {
        return quoteService.create(requestId, payload);
    }

    @PutMapping("/quotes/{id}")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE','ADMINISTRATEUR')")
    public QuoteDto update(@PathVariable UUID id, @Valid @RequestBody QuotePayload payload) {
        return quoteService.update(id, payload);
    }

    @DeleteMapping("/quotes/{id}")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE','ADMINISTRATEUR')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        quoteService.delete(id);
    }

    @PostMapping("/quotes/{id}/retain")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE','ADMINISTRATEUR')")
    public OrderDto retain(@PathVariable UUID id) {
        return quoteService.retain(id);
    }
}
