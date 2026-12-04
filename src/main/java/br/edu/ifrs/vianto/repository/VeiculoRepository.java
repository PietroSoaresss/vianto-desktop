package br.edu.ifrs.vianto.repository;

import java.util.List;
import java.util.Optional;

import br.edu.ifrs.vianto.model.Veiculo;
import jakarta.persistence.EntityManager;

public final class VeiculoRepository {
    public List<Veiculo> listar(EntityManager em) {
        return em.createQuery("select v from Veiculo v", Veiculo.class).getResultList();
    }

    public Optional<Veiculo> buscar(EntityManager em, long id) {
        return Optional.ofNullable(em.find(Veiculo.class, id));
    }

    public Optional<Veiculo> buscarPorPlaca(EntityManager em, String placa) {
        return em.createQuery("select v from Veiculo v where v.placa = :placa", Veiculo.class)
                .setParameter("placa", placa)
                .getResultStream()
                .findFirst();
    }

    public void inserir(EntityManager em, Veiculo veiculo) {
        em.persist(veiculo);
    }

    public void excluir(EntityManager em, Veiculo veiculo) {
        em.remove(veiculo);
    }
}
