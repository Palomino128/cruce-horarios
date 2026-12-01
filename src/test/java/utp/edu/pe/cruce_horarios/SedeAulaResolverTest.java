package utp.edu.pe.cruce_horarios;

import org.junit.jupiter.api.Test;
import utp.edu.pe.cruce_horarios.service.SedeAulaResolver;

import static org.junit.jupiter.api.Assertions.*;

class SedeAulaResolverTest {

    private final SedeAulaResolver resolver = new SedeAulaResolver();

    @Test
    void debeNormalizarYDetectarAulasVirtualesEstrictamentePorPrefijoAV() {
        assertEquals("AV063", resolver.normalizarAula("  av063 "));
        assertTrue(resolver.esAulaVirtual("AV063"));
        assertTrue(resolver.esAulaVirtual("av254"));
        assertFalse(resolver.esAulaVirtual("A0000"));
        assertFalse(resolver.esAulaVirtual("TV01"));
        assertFalse(resolver.esAulaVirtual("A101"));
    }

    @Test
    void debeResolverSedesArequipaYDetectarTrasladoInterSede() {
        assertEquals(SedeAulaResolver.SEDE_TACNA_ARICA, resolver.resolverSede("A101"));
        assertEquals(SedeAulaResolver.SEDE_TACNA_ARICA, resolver.resolverSede("BS102"));
        assertEquals(SedeAulaResolver.SEDE_PARRA_1, resolver.resolverSede("C302"));
        assertEquals(SedeAulaResolver.SEDE_PARRA_1, resolver.resolverSede("DS201"));
        assertEquals(SedeAulaResolver.SEDE_PARRA_2, resolver.resolverSede("H203"));
        assertEquals(SedeAulaResolver.SEDE_PARRA_2, resolver.resolverSede("IS202"));
        assertEquals(SedeAulaResolver.SEDE_VIRTUAL, resolver.resolverSede("AV010"));

        assertFalse(resolver.sonSedesDistintas("A101", "B204"));
        assertTrue(resolver.sonSedesDistintas("A101", "C302"));
        assertTrue(resolver.sonSedesDistintas("D201", "H105"));
        assertFalse(resolver.sonSedesDistintas("A101", "AV010"));
    }
}
