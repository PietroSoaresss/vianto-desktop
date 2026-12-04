package br.edu.ifrs.vianto.service;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import br.edu.ifrs.vianto.model.Veiculo;
import br.edu.ifrs.vianto.repository.BancoDados;
import br.edu.ifrs.vianto.repository.VeiculoRepository;
import br.edu.ifrs.vianto.repository.ViagemRepository;
import jakarta.persistence.EntityManager;

public final class VeiculoService {
    private final BancoDados banco;
    private final VeiculoRepository repositorio = new VeiculoRepository();
    private final ViagemRepository viagens = new ViagemRepository();

    public VeiculoService(BancoDados banco) {
        this.banco = banco;
    }

    public List<Veiculo> pesquisar(String termo) {
        String filtro = normalizarPlaca(termo);
        return banco.consultar(repositorio::listar).stream()
                .filter(veiculo -> veiculo.getPlaca().contains(filtro))
                .sorted(Comparator.comparing(Veiculo::getPlaca))
                .toList();
    }

    public Veiculo cadastrar(String placa, String modelo, boolean ativo) {
        String placaValida = validarPlaca(placa);
        String modeloValido = validarModelo(modelo);
        return banco.transacao(em -> {
            exigirPlacaLivre(em, placaValida, null);
            Veiculo veiculo = new Veiculo(placaValida, modeloValido, ativo);
            repositorio.inserir(em, veiculo);
            return veiculo;
        });
    }

    public Veiculo atualizar(long id, String placa, String modelo, boolean ativo) {
        String placaValida = validarPlaca(placa);
        String modeloValido = validarModelo(modelo);
        return banco.transacao(em -> {
            Veiculo veiculo = buscar(em, id);
            exigirPlacaLivre(em, placaValida, id);
            veiculo.setPlaca(placaValida);
            veiculo.setModelo(modeloValido);
            veiculo.setAtivo(ativo);
            return veiculo;
        });
    }

    public void excluir(long id) {
        banco.transacao(em -> {
            Veiculo veiculo = buscar(em, id);
            if (viagens.possuiVeiculo(em, id)) {
                throw new RegraNegocioException("Veículo vinculado a uma viagem. Inative o cadastro para preservar o histórico.");
            }
            repositorio.excluir(em, veiculo);
            return null;
        });
    }

    private Veiculo buscar(EntityManager em, long id) {
        return repositorio.buscar(em, id)
                .orElseThrow(() -> new RegraNegocioException("Veículo não encontrado. Atualize a lista."));
    }

    private void exigirPlacaLivre(EntityManager em, String placa, Long idAtual) {
        repositorio.buscarPorPlaca(em, placa)
                .filter(existente -> !existente.getId().equals(idAtual))
                .ifPresent(existente -> {
                    throw new RegraNegocioException("A placa " + placa + " já pertence a um veículo cadastrado.");
                });
    }

    private static String normalizarPlaca(String placa) {
        return placa == null ? "" : placa.strip().toUpperCase(Locale.ROOT).replaceAll("[\\s-]+", "");
    }

    private static String validarPlaca(String placa) {
        String valor = normalizarPlaca(placa);
        if (valor.isEmpty()) {
            throw new RegraNegocioException("Informe a placa do veículo.");
        }
        if (!valor.matches("[A-Z]{3}[0-9][A-Z0-9][0-9]{2}")) {
            throw new RegraNegocioException("Informe uma placa válida, como ABC-1234 ou ABC1D23.");
        }
        return valor;
    }

    private static String validarModelo(String modelo) {
        String valor = modelo == null ? "" : modelo.strip().replaceAll("\\s+", " ");
        if (valor.isEmpty()) {
            throw new RegraNegocioException("Informe o modelo do veículo.");
        }
        if (valor.length() > 120) {
            throw new RegraNegocioException("Use até 120 caracteres para o modelo do veículo.");
        }
        return valor;
    }
}
