package edu.sst.filmfestivalsubmissionportal;

import edu.sst.filmfestivalsubmissionportal.controller.FilmmakerProfileController;
import edu.sst.filmfestivalsubmissionportal.service.FilmmakerProfileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FilmmakerProfileController.class)
class GlobalExceptionHandlerCatchAllTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FilmmakerProfileService profileService;

    @Test
    void unexpectedExceptionReturnsSafeInternalServerError() throws Exception {
        when(profileService.findById(1L)).thenThrow(new RuntimeException("secret db failure"));

        mockMvc.perform(get("/api/profiles/1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("Internal server error"))
                .andExpect(jsonPath("$.path").value("/api/profiles/1"))
                .andExpect(jsonPath("$.errors").isMap())
                .andExpect(jsonPath("$.errors").isEmpty())
                .andExpect(content().json("{\"status\":500,\"message\":\"Internal server error\",\"path\":\"/api/profiles/1\",\"errors\":{}}", true));
    }
}
