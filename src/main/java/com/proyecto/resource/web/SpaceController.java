package com.proyecto.resource.web;

import com.proyecto.resource.domain.Space;
import com.proyecto.resource.identity.AdminOnly;
import com.proyecto.resource.service.SpaceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/resources/spaces")
@Tag(name = "Espacios")
public class SpaceController {

    private static final String PROBLEM = "application/problem+json";

    private final SpaceService service;

    public SpaceController(SpaceService service) {
        this.service = service;
    }

    @PostMapping
    @AdminOnly
    @Operation(summary = "Crear un espacio (US-RES-01)",
            description = "Solo ADMIN (RN-RES-09). El espacio nace ACTIVE; el nombre es único sin distinguir "
                    + "mayúsculas (RN-RES-01). Si falta la zona horaria se usa America/Bogota.")
    @ApiResponse(responseCode = "201", description = "Espacio creado y ACTIVE",
            headers = @Header(name = "Location", description = "URL del detalle del espacio"))
    @ApiResponse(responseCode = "400", description = "Datos inválidos: detalle por campo en `errors`",
            content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Falta la identidad (X-User-Id / X-User-Role)",
            content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "El usuario no es ADMIN",
            content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Ya existe un espacio con ese nombre (sin distinguir mayúsculas)",
            content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<SpaceResponse> create(@Valid @RequestBody CreateSpaceRequest request) {
        Space space = service.create(request.toData());
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}").build(space.getId());
        return ResponseEntity.created(location).body(SpaceResponse.from(space));
    }
}
