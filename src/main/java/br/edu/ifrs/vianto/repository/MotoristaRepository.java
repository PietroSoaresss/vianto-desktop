package br.edu.ifrs.vianto.repository;

import java.util.List;
import java.util.Optional;

import br.edu.ifrs.vianto.model.Motorista;
import jakarta.persistence.EntityManager;

/** Acesso JPA aos motoristas. A transação pertence a quem chama, para permitir compor operações. */
public final class MotoristaRepository {
    public List<Motorista> listar(EntityManager em) {
        return em.createQuery("select m from Motorista m", Motorista.class).getResultList();
    }

    public Optional<Motorista> buscar(EntityManager em, long id) {
        return Optional.ofNullable(em.find(Motorista.class, id));
    }

    public Optional<Motorista> buscarPorIdentificacao(EntityManager em, String identificacao) {
        return em.createQuery("select m from Motorista m where m.identificacao = :identificacao", Motorista.class)
                .setParameter("identificacao", identificacao)
                .getResultStream()
                .findFirst();
    }

    public void inserir(EntityManager em, Motorista motorista) {
        em.persist(motorista);
    }

    public void excluir(EntityManager em, Motorista motorista) {
        em.remove(motorista);
    }
}
