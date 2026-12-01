package com.awd.candidat.client;

import com.awd.candidat.dto.JobDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/**
 * Client Feign déclaratif vers le micro-service Job.
 *
 * name = "job" : nom du service Job dans Eureka (spring.application.name=job).
 * url  = job-service.url : vide par défaut, Feign découvre alors Job via Eureka et Spring Cloud
 *        LoadBalancer ; renseigner http://localhost:8082 pour un appel direct sans Eureka (énoncé).
 */
@FeignClient(name = "job", url = "${job-service.url:}")
public interface JobClient {

    @GetMapping("/api/jobs")
    List<JobDTO> findAll();

    @GetMapping("/api/jobs/{id}")
    JobDTO findById(@PathVariable("id") Long id);
}
