package com.storyhelper.controller;

import com.storyhelper.dto.DocumentDtos.DraftRequest;
import com.storyhelper.dto.DocumentDtos.DraftResponse;
import com.storyhelper.dto.DocumentDtos.NewVersionRequest;
import com.storyhelper.dto.DocumentDtos.VersionResponse;
import com.storyhelper.dto.DocumentDtos.VersionSummary;
import com.storyhelper.model.DocumentKind;
import com.storyhelper.model.DocumentOwner;
import com.storyhelper.service.StoryDocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Outlines (chapters and books) and text (chapters): the working draft, saved as the user edits, and
 * versions, created only on request. {@code owner} is "chapters" or "books"; {@code kind} is "outline"
 * or "text".
 */
@RestController
@RequestMapping("/api/{owner}/{ownerId}/documents/{kind}")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:5173")
public class DocumentController {

    private final StoryDocumentService documentService;

    @GetMapping
    public Mono<DraftResponse> getDraft(@PathVariable String owner, @PathVariable Long ownerId, @PathVariable String kind) {
        return documentService.getDraft(owner(owner), ownerId, kind(kind));
    }

    @PutMapping
    public Mono<DraftResponse> saveDraft(@PathVariable String owner, @PathVariable Long ownerId, @PathVariable String kind,
                                         @RequestBody DraftRequest request) {
        return documentService.saveDraft(owner(owner), ownerId, kind(kind), request.content());
    }

    @GetMapping("/versions")
    public Mono<List<VersionSummary>> listVersions(@PathVariable String owner, @PathVariable Long ownerId, @PathVariable String kind) {
        return documentService.listVersions(owner(owner), ownerId, kind(kind));
    }

    @PostMapping("/versions")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<VersionSummary> saveVersion(@PathVariable String owner, @PathVariable Long ownerId, @PathVariable String kind,
                                            @RequestBody NewVersionRequest request) {
        return documentService.saveVersion(owner(owner), ownerId, kind(kind), request.content(), request.label());
    }

    @GetMapping("/versions/{versionId}")
    public Mono<VersionResponse> getVersion(@PathVariable String owner, @PathVariable Long ownerId, @PathVariable String kind,
                                            @PathVariable Long versionId) {
        return documentService.getVersion(owner(owner), ownerId, kind(kind), versionId);
    }

    @PostMapping("/versions/{versionId}/restore")
    public Mono<DraftResponse> restoreVersion(@PathVariable String owner, @PathVariable Long ownerId, @PathVariable String kind,
                                              @PathVariable Long versionId) {
        return documentService.restoreVersion(owner(owner), ownerId, kind(kind), versionId);
    }

    private static DocumentOwner owner(String value) {
        return switch (value) {
            case "chapters" -> DocumentOwner.CHAPTER;
            case "books" -> DocumentOwner.BOOK;
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Nothing here has documents: " + value);
        };
    }

    private static DocumentKind kind(String value) {
        DocumentKind kind = DocumentKind.fromPath(value);
        if (kind == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No such document: " + value);
        }
        return kind;
    }
}
