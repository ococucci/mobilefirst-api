package com.orderfirst.api.web;

import com.orderfirst.api.model.Scoring;
import com.orderfirst.api.model.Segmentation;
import com.orderfirst.api.port.CataloguePort;
import com.orderfirst.api.port.EligibleOptionsPort;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Le territoire de l'adresse du client est transmis au catalogue (Castor) pour filtrer les offres. */
@SpringBootTest
@AutoConfigureMockMvc
class CatalogTerritoryTest {
    @Autowired
    private MockMvc mvc;

    @MockitoSpyBean
    private CataloguePort catalogue;

    @MockitoSpyBean
    private EligibleOptionsPort eligibleOptions;

    @Test
    void territoryIsPassedToTheCatalogue() throws Exception {
        mvc.perform(get("/api/v1/catalog/offers").param("territoire", "GUADELOUPE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").exists());
        verify(catalogue).offers("GUADELOUPE", null, null);
    }

    @Test
    void segmentationIsPassedToTheCatalogue() throws Exception {
        mvc.perform(get("/api/v1/catalog/offers").param("territoire", "MARTINIQUE").param("segmentation", "BUSINESS"))
                .andExpect(status().isOk());
        verify(catalogue).offers("MARTINIQUE", Segmentation.BUSINESS, null);
        mvc.perform(get("/api/v1/eligibleOffers/bl-60").param("territoire", "MARTINIQUE").param("segmentation", "GP"))
                .andExpect(status().isOk());
        verify(catalogue).offers("MARTINIQUE", Segmentation.GP, null);
        mvc.perform(get("/api/v1/catalog/offers").param("segmentation", "AUTRE")).andExpect(status().isBadRequest());
    }

    @Test
    void scoringIsPassedToTheCatalogue() throws Exception {
        mvc.perform(get("/api/v1/catalog/offers").param("territoire", "GUADELOUPE").param("segmentation", "GP").param("scoring", "ORANGE"))
                .andExpect(status().isOk());
        verify(catalogue).offers("GUADELOUPE", Segmentation.GP, Scoring.ORANGE);
        mvc.perform(get("/api/v1/eligibleOffers/bl-60").param("territoire", "GUYANE").param("scoring", "BLACK"))
                .andExpect(status().isOk());
        verify(catalogue).offers("GUYANE", null, Scoring.BLACK);
        mvc.perform(get("/api/v1/catalog/offers").param("scoring", "VERT")).andExpect(status().isBadRequest());
    }

    @Test
    void eligibleOptionsReceiveTerritoryAndSegmentation() throws Exception {
        mvc.perform(get("/api/v1/eligibleOptions/bl-60").param("territoire", "GUYANE").param("segmentation", "GP"))
                .andExpect(status().isOk());
        verify(eligibleOptions).eligibleOptions("bl-60", "GUYANE", Segmentation.GP);
        // Modification d'options : le serveur les déduit du client (pro en Guadeloupe).
        mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content("""
                {"flow":"options","customerId":"CL-000201","lineMsisdn":"0690400500","options":[{"id":"international"},{"id":"multisim"}],
                 "cgvAccepted":true,"privacyAccepted":true}"""));
        verify(eligibleOptions).eligibleOptions("nb-200", "GUADELOUPE", Segmentation.BUSINESS);
    }

    @Test
    void withoutTerritoryAllOffers() throws Exception {
        mvc.perform(get("/api/v1/catalog/offers").param("territoire", " ")).andExpect(status().isOk());
        verify(catalogue).offers(isNull(), isNull(), isNull());
    }
}
