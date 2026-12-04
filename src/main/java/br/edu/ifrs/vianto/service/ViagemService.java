package br.edu.ifrs.vianto.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import br.edu.ifrs.vianto.model.Motorista;
import br.edu.ifrs.vianto.model.StatusViagem;
import br.edu.ifrs.vianto.model.Veiculo;
import br.edu.ifrs.vianto.model.Viagem;
import br.edu.ifrs.vianto.repository.BancoDados;
import br.edu.ifrs.vianto.repository.MotoristaRepository;
import br.edu.ifrs.vianto.repository.VeiculoRepository;
import br.edu.ifrs.vianto.repository.ViagemRepository;
import jakarta.persistence.EntityManager;

public final class ViagemService {
    private static final Locale PT_BR = Locale.of("pt", "BR");

    private final BancoDados banco;
    private final ViagemRepository repositorio = new ViagemRepository();
    private final MotoristaRepository motoristas = new MotoristaRepository();
    private final VeiculoRepository veiculos = new VeiculoRepository();

    public ViagemService(BancoDados banco) {
        this.banco = banco;
    }

    public List<Viagem> pesquisar(String termo, StatusViagem status) {
        String filtro = termo == null ? "" : termo.strip().toLowerCase(PT_BR);
        return banco.consultar(repositorio::listar).stream()
                .filter(viagem -> status == null || viagem.getStatus() == status)
                .filter(viagem -> viagem.getOrigem().toLowerCase(PT_BR).contains(filtro)
                        || viagem.getDestino().toLowerCase(PT_BR).contains(filtro))
                .toList();
    }

    public Viagem cadastrar(String origem, String destino, LocalDate data, Long motoristaId, Long veiculoId) {
        String origemValida = validarLocal(origem, "a origem");
        String destinoValido = validarLocal(destino, "o destino");
        if (data == null) {
            throw new RegraNegocioException("Informe a data da viagem.");
        }
        if (motoristaId == null || motoristaId < 1) {
            throw new RegraNegocioException("Selecione um motorista para a viagem.");
        }
        if (veiculoId == null || veiculoId < 1) {
            throw new RegraNegocioException("Selecione um veículo para a viagem.");
        }
        return banco.transacao(em -> {
            Motorista motorista = motoristas.buscar(em, motoristaId)
                    .orElseThrow(() -> new RegraNegocioException("Motorista não encontrado. Atualize a lista."));
            Veiculo veiculo = veiculos.buscar(em, veiculoId)
                    .orElseThrow(() -> new RegraNegocioException("Veículo não encontrado. Atualize a lista."));
            Viagem viagem = new Viagem(origemValida, destinoValido, data, motorista, veiculo);
            repositorio.inserir(em, viagem);
            return viagem;
        });
    }

    public Viagem iniciar(long id) {
        return banco.transacao(em -> {
            Viagem viagem = buscar(em, id);
            if (viagem.getStatus() != StatusViagem.PLANEJADA) {
                throw new RegraNegocioException("Somente uma viagem planejada pode ser iniciada.");
            }
            if (!viagem.getMotorista().isAtivo()) {
                throw new RegraNegocioException("Motorista inativo. Ative o cadastro antes de iniciar a viagem.");
            }
            if (!viagem.getVeiculo().isAtivo()) {
                throw new RegraNegocioException("Veículo inativo. Ative o cadastro antes de iniciar a viagem.");
            }
            if (repositorio.motoristaEmAndamento(em, viagem.getMotorista().getId())) {
                throw new RegraNegocioException("Motorista já está em outra viagem em andamento.");
            }
            if (repositorio.veiculoEmAndamento(em, viagem.getVeiculo().getId())) {
                throw new RegraNegocioException("Veículo já está em outra viagem em andamento.");
            }
            viagem.setStatus(StatusViagem.EM_ANDAMENTO);
            return viagem;
        });
    }

    public Viagem finalizar(long id) {
        return banco.transacao(em -> {
            Viagem viagem = buscar(em, id);
            if (viagem.getStatus() != StatusViagem.EM_ANDAMENTO) {
                throw new RegraNegocioException("Somente uma viagem em andamento pode ser finalizada.");
            }
            viagem.setStatus(StatusViagem.FINALIZADA);
            return viagem;
        });
    }

    public Viagem cancelar(long id) {
        return banco.transacao(em -> {
            Viagem viagem = buscar(em, id);
            if (viagem.getStatus() != StatusViagem.PLANEJADA && viagem.getStatus() != StatusViagem.EM_ANDAMENTO) {
                throw new RegraNegocioException("Somente uma viagem planejada ou em andamento pode ser cancelada.");
            }
            viagem.setStatus(StatusViagem.CANCELADA);
            return viagem;
        });
    }

    private Viagem buscar(EntityManager em, long id) {
        return repositorio.buscar(em, id)
                .orElseThrow(() -> new RegraNegocioException("Viagem não encontrada. Atualize o histórico."));
    }

    private static String validarLocal(String valor, String campo) {
        String texto = valor == null ? "" : valor.strip().replaceAll("\\s+", " ");
        if (texto.isEmpty()) {
            throw new RegraNegocioException("Informe " + campo + " da viagem.");
        }
        if (texto.length() > 120) {
            throw new RegraNegocioException("Use até 120 caracteres para " + campo + " da viagem.");
        }
        return texto;
    }
}
