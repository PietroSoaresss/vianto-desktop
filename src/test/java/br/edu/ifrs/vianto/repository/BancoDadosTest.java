package br.edu.ifrs.vianto.repository;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BancoDadosTest {
    @TempDir
    Path diretorioTemporario;

    @Test
    void abreSqliteNoCaminhoEscolhidoComChavesEstrangeiras() {
        Path arquivo = diretorioTemporario.resolve("dados de teste").resolve("vianto.sqlite");

        try (BancoDados banco = assertDoesNotThrow(() -> BancoDados.abrir(arquivo))) {
            Number chavesEstrangeiras = banco.consultar(em ->
                    (Number) em.createNativeQuery("PRAGMA foreign_keys").getSingleResult());

            assertEquals(1, chavesEstrangeiras.intValue());
            assertTrue(Files.isRegularFile(arquivo));
        }
    }

    @Test
    void preservaSomenteEscritasConfirmadasAoReabrirBanco() {
        Path arquivo = diretorioTemporario.resolve("vianto.sqlite");

        try (BancoDados banco = assertDoesNotThrow(() -> BancoDados.abrir(arquivo))) {
            banco.transacao(em -> em.createNativeQuery("CREATE TABLE teste (valor INTEGER)").executeUpdate());
            banco.transacao(em -> em.createNativeQuery("INSERT INTO teste VALUES (10)").executeUpdate());

            var falha = new IllegalStateException("Falha após escrever");
            var recebida = assertThrows(IllegalStateException.class, () -> banco.transacao(em -> {
                em.createNativeQuery("INSERT INTO teste VALUES (20)").executeUpdate();
                throw falha;
            }));
            assertSame(falha, recebida);
        }

        try (BancoDados banco = assertDoesNotThrow(() -> BancoDados.abrir(arquivo))) {
            Number soma = banco.consultar(em ->
                    (Number) em.createNativeQuery("SELECT SUM(valor) FROM teste").getSingleResult());

            assertEquals(10, soma.intValue());
        }
    }
}
