package google_drive.controllers;

import google_drive.dtos.req.FolderRequest;
import google_drive.dtos.req.RenameFileRequest;
import google_drive.dtos.res.FolderResponse;
import google_drive.security.AuthenticatedUser;
import google_drive.services.FolderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/pastas")
public class FolderController {
    private final FolderService folderService;

    public FolderController(FolderService folderService) {
        this.folderService = folderService;
    }

    @PostMapping
    public ResponseEntity<FolderResponse> create(@Valid @RequestBody FolderRequest request, @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(folderService.create(request, user.id()));
    }

    @GetMapping
    public ResponseEntity<List<FolderResponse>> list(@RequestParam(required = false) String pastaPaiId, @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(folderService.list(pastaPaiId, user.id()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<FolderResponse> rename(@PathVariable String id, @Valid @RequestBody RenameFileRequest request, @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(folderService.rename(id, request.name(), user.id()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id, @AuthenticationPrincipal AuthenticatedUser user) {
        folderService.delete(id, user.id());
        return ResponseEntity.noContent().build();
    }
}
