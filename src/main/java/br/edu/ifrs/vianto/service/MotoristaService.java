package br.edu.ifrs.vianto.service;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import br.edu.ifrs.vianto.model.Motorista;
import br.edu.ifrs.vianto.repository.BancoDados;
import br.edu.ifrs.vianto.repository.MotoristaRepository;
import br.edu.ifrs.vianto.repository.ViagemRepository;
import jakarta.persistence.EntityManager;

public final class MotoristaService {
    private static final Locale PT_BR = Locale.of("pt", "BR");

    private final BancoDados banco;
    private final MotoristaRepository repositorio = new MotoristaRepository();
    private final ViagemRepository viagens = new ViagemRepository();

    public MotoristaService(BancoDados banco) {
        this.banco = banco;
    }

    /** Lista os motoristas cujo nome contém o termo, sem diferenciar maiúsculas, em ordem alfabética. */
    public List<Motorista> pesquisar(String termo) {
        String filtro = termo == null ? "" : termo.strip().toLowerCase(PT_BR);
        Collator ordem = Collator.getInstance(PT_BR);
        // ponytail: filtro em memória basta para a frota acadêmica; mover para a consulta se o volume crescer
        return banco.consultar(repositorio::listar).stream()
                .filter(m -> m.getNome().toLowerCase(PT_BR).contains(filtro))
                .sorted(Comparator.comparing(Motorista::getNome, ordem))
                .toList();
    }

    public Motorista cadastrar(String nome, String identificacao, boolean ativo) {
        String nomeValido = nome(nome);
        String identificacaoValida = identificacao(identificacao);
        return banco.transacao(em -> {
            exigirIdentificacaoLivre(em, identificacaoValida, null);
            var motorista = new Motorista(nomeValido, identificacaoValida, ativo);
            repositorio.inserir(em, motorista);
            return motorista;
        });
    }

    public Motorista atualizar(long id, String nome, String identificacao, boolean ativo) {
        String nomeValido = nome(nome);
        String identificacaoValida = identificacao(identificacao);
        return banco.transacao(em -> {
            Motorista motorista = buscar(em, id);
            exigirIdentificacaoLivre(em, identificacaoValida, id);
            motorista.setNome(nomeValido);
            motorista.setIdentificacao(identificacaoValida);
            motorista.setAtivo(ativo);
            return motorista;
        });
    }

    public void excluir(long id) {
        banco.transacao(em -> {
            Motorista motorista = buscar(em, id);
            if (viagens.possuiMotorista(em, id)) {
                throw new RegraNegocioException("Motorista vinculado a uma viagem. Inative o cadastro para preservar o histórico.");
            }
            repositorio.excluir(em, motorista);
            return null;
        });
    }

    private Motorista buscar(EntityManager em, long id) {
        return repositorio.buscar(em, id)
                .orElseThrow(() -> new RegraNegocioException("Motorista não encontrado. Atualize a lista."));
    }

    private void exigirIdentificacaoLivre(EntityManager em, String identificacao, Long idAtual) {
        repositorio.buscarPorIdentificacao(em, identificacao)
                .filter(existente -> !existente.getId().equals(idAtual))
                .ifPresent(existente -> {
                    throw new RegraNegocioException(
                            "A identificação " + identificacao + " já pertence a " + existente.getNome() + ".");
                });
    }

    private static String nome(String valor) {
        return texto(valor, "o nome do motorista", 120);
    }

    private static String identificacao(String valor) {
        return texto(valor, "a identificação do motorista", 30).toUpperCase(PT_BR);
    }

    private static String texto(String valor, String campo, int limite) {
        String limpo = valor == null ? "" : valor.strip().replaceAll("\\s+", " ");
        if (limpo.isEmpty()) {
            throw new RegraNegocioException("Informe " + campo + ".");
        }
        if (limpo.length() > limite) {
            throw new RegraNegocioException("Use até " + limite + " caracteres para " + campo + ".");
        }
        return limpo;
    }
}
