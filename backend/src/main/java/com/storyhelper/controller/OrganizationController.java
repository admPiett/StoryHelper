package com.storyhelper.controller;

import com.storyhelper.dto.OrganizationDtos.OrganizationDetailResponse;
import com.storyhelper.dto.OrganizationDtos.OrganizationRequest;
import com.storyhelper.dto.OrganizationDtos.OrganizationResponse;
import com.storyhelper.dto.PaginatedResponse;
import com.storyhelper.repository.OrganizationRepository;
import com.storyhelper.service.OrganizationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/** Organizations such as armies, governments, schools and religious orders, in any number of series. */
@RestController
@RequestMapping("/api/organizations")
@RequiredArgsConstructor
public class OrganizationController {

    private final OrganizationService organizationService;

    /** Organizations by name; every filter is optional and they combine. */
    @GetMapping
    public Mono<PaginatedResponse<OrganizationResponse>> getOrganizations(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Long seriesId,
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Long chapterId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String search) {
        return organizationService.getOrganizations(page, size,
                new OrganizationRepository.Filter(seriesId, bookId, chapterId, type, search));
    }

    @GetMapping("/{id}")
    public Mono<OrganizationDetailResponse> getOrganization(@PathVariable Long id) {
        return organizationService.getOrganization(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<OrganizationDetailResponse> createOrganization(@RequestBody OrganizationRequest request) {
        return organizationService.createOrganization(request);
    }

    @PutMapping("/{id}")
    public Mono<OrganizationDetailResponse> updateOrganization(@PathVariable Long id, @RequestBody OrganizationRequest request) {
        return organizationService.updateOrganization(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> deleteOrganization(@PathVariable Long id) {
        return organizationService.deleteOrganization(id);
    }
}
