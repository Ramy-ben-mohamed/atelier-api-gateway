package com.awd.candidat.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Job reçu du micro-service Job via OpenFeign (sous-ensemble de JobResponse).
 * Simple objet de transfert : il n'est pas persisté dans la base de Candidat.
 */
@Schema(description = "Job returned by the Job microservice")
public class JobDTO {

    @Schema(example = "1")
    private Long id;

    @Schema(example = "Java Spring Boot Developer")
    private String name;

    @Schema(example = "true")
    private boolean available;

    public JobDTO() {
    }

    public JobDTO(Long id, String name, boolean available) {
        this.id = id;
        this.name = name;
        this.available = available;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; }
}
