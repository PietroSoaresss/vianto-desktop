package br.edu.ifrs.vianto.repository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.Function;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

public final class BancoDados implements AutoCloseable {
    private final EntityManagerFactory fabrica;

    private BancoDados(EntityManagerFactory fabrica) {
        this.fabrica = fabrica;
    }

    public static BancoDados abrir(Path caminho) throws IOException {
        Path arquivo = caminho.toAbsolutePath().normalize();
        Path diretorio = arquivo.getParent();
        if (diretorio == null || Files.isDirectory(arquivo)) {
            throw new IOException("O caminho do banco precisa identificar um arquivo.");
        }
        Files.createDirectories(diretorio);

        Map<String, String> configuracao = Map.of("jakarta.persistence.jdbc.url", "jdbc:sqlite:" + arquivo);
        return new BancoDados(Persistence.createEntityManagerFactory("vianto", configuracao));
    }

    public <T> T consultar(Function<EntityManager, T> consulta) {
        try (EntityManager em = fabrica.createEntityManager()) {
            return consulta.apply(em);
        }
    }

    public <T> T transacao(Function<EntityManager, T> operacao) {
        return consultar(em -> {
            var transacao = em.getTransaction();
            try {
                transacao.begin();
                T resultado = operacao.apply(em);
                transacao.commit();
                return resultado;
            } catch (RuntimeException | Error falha) {
                try {
                    if (transacao.isActive()) {
                        transacao.rollback();
                    }
                } catch (RuntimeException falhaRollback) {
                    falha.addSuppressed(falhaRollback);
                }
                throw falha;
            }
        });
    }

    @Override
    public void close() {
        fabrica.close();
    }
}
