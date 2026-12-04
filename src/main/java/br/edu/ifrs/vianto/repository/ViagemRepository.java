package br.edu.ifrs.vianto.repository;

import java.util.List;
import java.util.Optional;

import br.edu.ifrs.vianto.model.StatusViagem;
import br.edu.ifrs.vianto.model.Viagem;
import jakarta.persistence.EntityManager;

public final class ViagemRepository {
    public List<Viagem> listar(EntityManager em) {
        return em.createQuery("select v from Viagem v join fetch v.motorista join fetch v.veiculo "
                + "order by v.data desc, v.id desc", Viagem.class).getResultList();
    }

    public Optional<Viagem> buscar(EntityManager em, long id) {
        return em.createQuery("select v from Viagem v join fetch v.motorista join fetch v.veiculo "
                + "where v.id = :id", Viagem.class)
                .setParameter("id", id)
                .getResultStream()
                .findFirst();
    }

    public void inserir(EntityManager em, Viagem viagem) {
        em.persist(viagem);
    }

    public boolean motoristaEmAndamento(EntityManager em, long motoristaId) {
        return em.createQuery("select count(v) from Viagem v "
                + "where v.motorista.id = :id and v.status = :status", Long.class)
                .setParameter("id", motoristaId)
                .setParameter("status", StatusViagem.EM_ANDAMENTO)
                .getSingleResult() > 0;
    }

    public boolean veiculoEmAndamento(EntityManager em, long veiculoId) {
        return em.createQuery("select count(v) from Viagem v "
                + "where v.veiculo.id = :id and v.status = :status", Long.class)
                .setParameter("id", veiculoId)
                .setParameter("status", StatusViagem.EM_ANDAMENTO)
                .getSingleResult() > 0;
    }

    public boolean possuiMotorista(EntityManager em, long motoristaId) {
        return em.createQuery("select count(v) from Viagem v where v.motorista.id = :id", Long.class)
                .setParameter("id", motoristaId)
                .getSingleResult() > 0;
    }

    public boolean possuiVeiculo(EntityManager em, long veiculoId) {
        return em.createQuery("select count(v) from Viagem v where v.veiculo.id = :id", Long.class)
                .setParameter("id", veiculoId)
                .getSingleResult() > 0;
    }
}
