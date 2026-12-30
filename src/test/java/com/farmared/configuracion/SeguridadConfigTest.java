package com.farmared.configuracion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.ZoneId;
import java.util.TimeZone;

import org.junit.jupiter.api.Test;

class SeguridadConfigTest {

    // HU-14: de esta hora depende qué lotes están vencidos
    @Test
    void reloj_usaLaHoraDeGuatemalaAunqueElServidorEsteEnOtraZona() {
        TimeZone original = TimeZone.getDefault();
        try {
            // Dado un servidor en UTC, como un contenedor de Docker
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));

            // Cuando se pide el reloj, entonces usa la hora de Guatemala
            assertEquals(ZoneId.of("America/Guatemala"), new SeguridadConfig().reloj().getZone());
        } finally {
            TimeZone.setDefault(original);
        }
    }
}
