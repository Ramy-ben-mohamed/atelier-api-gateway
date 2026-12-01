package com.awd.candidat;

import com.awd.candidat.client.JobClient;
import com.awd.candidat.dto.JobDTO;
import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Atelier OpenFeign : le micro-service Job est simulé (mock du client Feign). */
@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class JobFeignIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private JobClient jobClient;

    private static final JobDTO JAVA = new JobDTO(1L, "Java Spring Boot Developer", true);
    private static final JobDTO WEB = new JobDTO(2L, "Web Developer", false);

    private static FeignException.NotFound notFound() {
        Request request = Request.create(Request.HttpMethod.GET, "/api/jobs/99", Map.of(), null,
                StandardCharsets.UTF_8, null);
        return new FeignException.NotFound("404", request, null, Map.of());
    }

    private long createCandidate() throws Exception {
        String json = mvc.perform(post("/mic1/candidates").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstname\":\"Sami\",\"lastname\":\"Ben\",\"email\":\"sami@example.com\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(json.replaceAll(".*\"id\":(\\d+).*", "$1"));
    }

    @Test
    void listsAndFindsJobsThroughFeign() throws Exception {
        when(jobClient.findAll()).thenReturn(List.of(JAVA, WEB));
        when(jobClient.findById(1L)).thenReturn(JAVA);

        mvc.perform(get("/mic1/candidates/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].name").value("Web Developer"));

        mvc.perform(get("/mic1/candidates/jobs/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Java Spring Boot Developer"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownJobReturns404() throws Exception {
        when(jobClient.findById(99L)).thenThrow(notFound());
        mvc.perform(get("/mic1/candidates/jobs/99")).andExpect(status().isNotFound());
    }

    @Test
    void savesAndListsFavoriteJobs() throws Exception {
        when(jobClient.findById(1L)).thenReturn(JAVA);
        when(jobClient.findById(2L)).thenReturn(WEB);
        long id = createCandidate();

        mvc.perform(post("/mic1/candidates/" + id + "/favorite-jobs/1"))
                .andExpect(status().isOk())
                .andExpect(content().string("Job saved as favorite successfully."));
        mvc.perform(post("/mic1/candidates/" + id + "/favorite-jobs/2")).andExpect(status().isOk());
        // un doublon n'est pas ajouté deux fois (Set)
        mvc.perform(post("/mic1/candidates/" + id + "/favorite-jobs/2")).andExpect(status().isOk());

        mvc.perform(get("/mic1/candidates/" + id + "/favorite-jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[1].name").value("Web Developer"));
    }

    @Test
    void favoriteWithUnknownJobOrCandidateReturns404() throws Exception {
        when(jobClient.findById(anyLong())).thenThrow(notFound());
        long id = createCandidate();

        mvc.perform(post("/mic1/candidates/" + id + "/favorite-jobs/99"))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Job not found with ID: 99"));
        mvc.perform(get("/mic1/candidates/" + id + "/favorite-jobs"))
                .andExpect(jsonPath("$.length()").value(0));

        mvc.perform(post("/mic1/candidates/999/favorite-jobs/1")).andExpect(status().isNotFound());
        mvc.perform(get("/mic1/candidates/999/favorite-jobs")).andExpect(status().isNotFound());
    }
}
