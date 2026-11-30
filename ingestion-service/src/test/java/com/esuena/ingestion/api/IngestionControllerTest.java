package com.esuena.ingestion.api;

import com.esuena.ingestion.application.IngestionAlreadyRunningException;
import com.esuena.ingestion.application.IngestionTrigger;
import com.esuena.ingestion.application.LatestIngestionReportStore;
import com.esuena.ingestion.application.RunIngestionUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(IngestionController.class)
class IngestionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RunIngestionUseCase runIngestionUseCase;

    @Test
    void answersConflictWhenAnIngestionIsAlreadyRunning() throws Exception {
        // given
        when(runIngestionUseCase.runIngestion(IngestionTrigger.MANUAL)).thenThrow(new IngestionAlreadyRunningException());

        // when / then
        mockMvc.perform(post("/api/ingestions"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").value("Ingestion in progress"));
    }

    @Test
    void answersNotFoundWhenNoIngestionHasFinishedYet() throws Exception {
        // given

        // when / then
        mockMvc.perform(get("/api/ingestions/latest"))
                .andExpect(status().isNotFound());
    }

    @TestConfiguration
    static class EmptyLatestReportStoreConfiguration {

        @Bean
        LatestIngestionReportStore latestIngestionReportStore() {
            return new LatestIngestionReportStore();
        }
    }
}
