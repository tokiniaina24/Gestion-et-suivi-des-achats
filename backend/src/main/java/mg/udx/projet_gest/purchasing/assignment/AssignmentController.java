package mg.udx.projet_gest.purchasing.assignment;

import jakarta.validation.Valid;
import mg.udx.projet_gest.common.web.PageResponse;
import mg.udx.projet_gest.purchasing.assignment.dto.AssignmentDtos.AssignableLine;
import mg.udx.projet_gest.purchasing.assignment.dto.AssignmentDtos.AssignmentDetail;
import mg.udx.projet_gest.purchasing.assignment.dto.AssignmentDtos.AssignmentDto;
import mg.udx.projet_gest.purchasing.assignment.dto.AssignmentDtos.CreatePayload;
import mg.udx.projet_gest.purchasing.assignment.dto.AssignmentDtos.ReassignPayload;
import mg.udx.projet_gest.purchasing.assignment.dto.AssignmentDtos.RevokePayload;
import mg.udx.projet_gest.purchasing.assignment.dto.AssignmentDtos.SummaryLine;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Parc et affectations — doc 05 §5.11. */
@RestController
@RequestMapping("/api/v1/assignments")
public class AssignmentController {

    private final AssignmentService assignmentService;

    public AssignmentController(AssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @GetMapping
    public PageResponse<AssignmentDto> list(@RequestParam(required = false) String q,
                                            @RequestParam(required = false) UUID agencyId,
                                            @RequestParam(required = false) UUID serviceId,
                                            @RequestParam(required = false) UUID userId,
                                            @RequestParam(required = false) AssignmentEntity.Status status,
                                            @RequestParam(required = false) String condition,
                                            @RequestParam(required = false) String categoryCode,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        return assignmentService.list(
                new AssignmentFilter(q, agencyId, serviceId, userId, status, condition, categoryCode), page, size);
    }

    @GetMapping("/{id}")
    public AssignmentDetail detail(@PathVariable UUID id) {
        return assignmentService.detail(id);
    }

    @GetMapping("/assignable-lines")
    public List<AssignableLine> assignableLines(@RequestParam(required = false) String q) {
        return assignmentService.assignableLines(q);
    }

    @GetMapping("/summary")
    public List<SummaryLine> summary(@RequestParam UUID orderId) {
        return assignmentService.summaryForOrder(orderId);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('GESTIONNAIRE','ADMINISTRATEUR')")
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentDto create(@Valid @RequestBody CreatePayload payload) {
        return assignmentService.create(payload);
    }

    @PostMapping("/{id}/revoke")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE','ADMINISTRATEUR')")
    public AssignmentDto revoke(@PathVariable UUID id, @RequestBody(required = false) RevokePayload payload) {
        return assignmentService.revoke(id, payload == null ? null : payload.reason());
    }

    @PostMapping("/{id}/reassign")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE','ADMINISTRATEUR')")
    public AssignmentDto reassign(@PathVariable UUID id, @RequestBody ReassignPayload payload) {
        return assignmentService.reassign(id, payload);
    }
}
