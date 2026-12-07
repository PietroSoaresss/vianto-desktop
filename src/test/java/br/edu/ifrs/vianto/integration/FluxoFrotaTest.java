package br.edu.ifrs.vianto.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.edu.ifrs.vianto.model.Motorista;
import br.edu.ifrs.vianto.model.StatusViagem;
import br.edu.ifrs.vianto.model.Veiculo;
import br.edu.ifrs.vianto.model.Viagem;
import br.edu.ifrs.vianto.repository.BancoDados;
import br.edu.ifrs.vianto.service.MotoristaService;
import br.edu.ifrs.vianto.service.RegraNegocioException;
import br.edu.ifrs.vianto.service.VeiculoService;
import br.edu.ifrs.vianto.service.ViagemService;

class FluxoFrotaTest {
    private static final LocalDate DATA = LocalDate.of(2026, 12, 8);

    @TempDir
    Path diretorioTemporario;

    @Test
    void cadastraAlocaBloqueiaConflitosFinalizaERecuperaHistoricoAposReabrir() throws Exception {
        Path arquivo = diretorioTemporario.resolve("fluxo-completo.sqlite");
        long motoristaId;
        long veiculoId;
        long principalId;
        long mesmoMotoristaId;
        long mesmoVeiculoId;

        try (BancoDados banco = BancoDados.abrir(arquivo)) {
            MotoristaService motoristas = new MotoristaService(banco);
            VeiculoService veiculos = new VeiculoService(banco);
            ViagemService viagens = new ViagemService(banco);

            Motorista ana = motoristas.cadastrar("  Ana   Souza ", " mot-001 ", true);
            Motorista bruno = motoristas.cadastrar("Bruno Lima", "MOT-002", true);
            Veiculo van = veiculos.cadastrar(" abc-1234 ", "  Van   Acadêmica ", true);
            Veiculo onibus = veiculos.cadastrar("DEF1G23", "Ônibus Acadêmico", true);
            assertNotNull(ana.getId());
            assertNotNull(van.getId());
            motoristaId = ana.getId();
            veiculoId = van.getId();

            Viagem principal = viagens.cadastrar("Ibirubá", "Cruz Alta", DATA, ana.getId(), van.getId());
            Viagem mesmoMotorista = viagens.cadastrar("Porto Alegre", "Passo Fundo", DATA.plusDays(1),
                    ana.getId(), onibus.getId());
            Viagem mesmoVeiculo = viagens.cadastrar("Santa Maria", "Rodoviária Fictícia", DATA.plusDays(2),
                    bruno.getId(), van.getId());
            principalId = principal.getId();
            mesmoMotoristaId = mesmoMotorista.getId();
            mesmoVeiculoId = mesmoVeiculo.getId();

            assertEquals(StatusViagem.PLANEJADA, principal.getStatus());
            assertEquals(StatusViagem.EM_ANDAMENTO, viagens.iniciar(principalId).getStatus());
        }

        try (BancoDados banco = BancoDados.abrir(arquivo)) {
            ViagemService viagens = new ViagemService(banco);

            RegraNegocioException motoristaOcupado = assertThrows(RegraNegocioException.class,
                    () -> viagens.iniciar(mesmoMotoristaId));
            RegraNegocioException veiculoOcupado = assertThrows(RegraNegocioException.class,
                    () -> viagens.iniciar(mesmoVeiculoId));
            assertTrue(motoristaOcupado.getMessage().contains("Motorista"));
            assertTrue(veiculoOcupado.getMessage().contains("Veículo"));
            assertEquals(StatusViagem.PLANEJADA, buscar(viagens, mesmoMotoristaId).getStatus());
            assertEquals(StatusViagem.PLANEJADA, buscar(viagens, mesmoVeiculoId).getStatus());
            assertEquals(1, viagens.pesquisar(null, StatusViagem.EM_ANDAMENTO).size());

            assertEquals(StatusViagem.FINALIZADA, viagens.finalizar(principalId).getStatus());
            assertEquals(StatusViagem.EM_ANDAMENTO, viagens.iniciar(mesmoMotoristaId).getStatus());
            assertEquals(StatusViagem.EM_ANDAMENTO, viagens.iniciar(mesmoVeiculoId).getStatus());
            assertEquals(StatusViagem.CANCELADA, viagens.cancelar(mesmoVeiculoId).getStatus());
        }

        try (BancoDados banco = BancoDados.abrir(arquivo)) {
            MotoristaService motoristas = new MotoristaService(banco);
            VeiculoService veiculos = new VeiculoService(banco);
            ViagemService viagens = new ViagemService(banco);

            assertEquals(2, motoristas.pesquisar(null).size());
            assertEquals(2, veiculos.pesquisar(null).size());
            Motorista ana = motoristas.pesquisar("ANA").getFirst();
            Veiculo van = veiculos.pesquisar("abc-1234").getFirst();
            assertEquals(motoristaId, ana.getId().longValue());
            assertEquals(veiculoId, van.getId().longValue());
            assertEquals("Ana Souza", ana.getNome());
            assertEquals("MOT-001", ana.getIdentificacao());
            assertEquals("Van Acadêmica", van.getModelo());

            List<Viagem> historico = viagens.pesquisar(null, null);
            assertEquals(3, historico.size());
            Viagem principal = buscar(viagens, principalId);
            assertEquals(StatusViagem.FINALIZADA, principal.getStatus());
            assertEquals("Ibirubá", principal.getOrigem());
            assertEquals("Cruz Alta", principal.getDestino());
            assertEquals(DATA, principal.getData());
            assertEquals(motoristaId, principal.getMotorista().getId().longValue());
            assertEquals(veiculoId, principal.getVeiculo().getId().longValue());
            assertEquals("Ana Souza", principal.getMotorista().getNome());
            assertEquals("ABC1234", principal.getVeiculo().getPlaca());
            assertEquals(StatusViagem.EM_ANDAMENTO, buscar(viagens, mesmoMotoristaId).getStatus());
            assertEquals(StatusViagem.CANCELADA, buscar(viagens, mesmoVeiculoId).getStatus());
            assertEquals(List.of(mesmoVeiculoId), viagens.pesquisar("RODOVIÁRIA", StatusViagem.CANCELADA)
                    .stream().map(Viagem::getId).toList());

            Viagem proxima = viagens.cadastrar("Campus Fictício", "Terminal Acadêmico", DATA.plusDays(3),
                    motoristaId, veiculoId);
            assertThrows(RegraNegocioException.class, () -> viagens.iniciar(proxima.getId()));
            assertEquals(StatusViagem.PLANEJADA, buscar(viagens, proxima.getId()).getStatus());
            viagens.finalizar(mesmoMotoristaId);
            assertEquals(StatusViagem.EM_ANDAMENTO, viagens.iniciar(proxima.getId()).getStatus());
            viagens.finalizar(proxima.getId());
            assertEquals(4, viagens.pesquisar(null, null).size());
        }
    }

    @Test
    void cancelaAposReabrirLiberaFrotaEPreservaVinculosAoInativar() throws Exception {
        Path arquivo = diretorioTemporario.resolve("cancelamento-historico.sqlite");
        long motoristaId;
        long veiculoId;
        long primeiraId;
        long segundaId;

        try (BancoDados banco = BancoDados.abrir(arquivo)) {
            MotoristaService motoristas = new MotoristaService(banco);
            VeiculoService veiculos = new VeiculoService(banco);
            ViagemService viagens = new ViagemService(banco);
            Motorista clara = motoristas.cadastrar("Clara Fictícia", "MOT-003", true);
            Veiculo veiculo = veiculos.cadastrar("GHI2J34", "Furgão Acadêmico", true);
            motoristaId = clara.getId();
            veiculoId = veiculo.getId();
            primeiraId = viagens.cadastrar("Campus Norte", "Campus Sul", DATA, motoristaId, veiculoId).getId();
            segundaId = viagens.cadastrar("Campus Sul", "Campus Norte", DATA.plusDays(1),
                    motoristaId, veiculoId).getId();
            viagens.iniciar(primeiraId);
        }

        try (BancoDados banco = BancoDados.abrir(arquivo)) {
            MotoristaService motoristas = new MotoristaService(banco);
            VeiculoService veiculos = new VeiculoService(banco);
            ViagemService viagens = new ViagemService(banco);

            assertThrows(RegraNegocioException.class, () -> viagens.iniciar(segundaId));
            assertEquals(StatusViagem.CANCELADA, viagens.cancelar(primeiraId).getStatus());
            assertEquals(StatusViagem.EM_ANDAMENTO, viagens.iniciar(segundaId).getStatus());
            viagens.finalizar(segundaId);

            assertThrows(RegraNegocioException.class, () -> motoristas.excluir(motoristaId));
            assertThrows(RegraNegocioException.class, () -> veiculos.excluir(veiculoId));
            motoristas.atualizar(motoristaId, "Clara Fictícia", "MOT-003", false);
            veiculos.atualizar(veiculoId, "GHI2J34", "Furgão Acadêmico", false);

            Viagem terceira = viagens.cadastrar("Terminal Fictício", "Campus Norte", DATA.plusDays(2),
                    motoristaId, veiculoId);
            RegraNegocioException motoristaInativo = assertThrows(RegraNegocioException.class,
                    () -> viagens.iniciar(terceira.getId()));
            assertTrue(motoristaInativo.getMessage().contains("Motorista inativo"));
            motoristas.atualizar(motoristaId, "Clara Fictícia", "MOT-003", true);
            RegraNegocioException veiculoInativo = assertThrows(RegraNegocioException.class,
                    () -> viagens.iniciar(terceira.getId()));
            assertTrue(veiculoInativo.getMessage().contains("Veículo inativo"));
            assertEquals(StatusViagem.PLANEJADA, buscar(viagens, terceira.getId()).getStatus());
            veiculos.atualizar(veiculoId, "GHI2J34", "Furgão Acadêmico", true);
            viagens.iniciar(terceira.getId());
            viagens.finalizar(terceira.getId());
            motoristas.atualizar(motoristaId, "Clara Fictícia", "MOT-003", false);
            veiculos.atualizar(veiculoId, "GHI2J34", "Furgão Acadêmico", false);
        }

        try (BancoDados banco = BancoDados.abrir(arquivo)) {
            ViagemService viagens = new ViagemService(banco);
            List<Viagem> historico = viagens.pesquisar(null, null);
            assertEquals(3, historico.size());
            assertEquals(StatusViagem.CANCELADA, buscar(viagens, primeiraId).getStatus());
            assertEquals(StatusViagem.FINALIZADA, buscar(viagens, segundaId).getStatus());
            assertEquals(2, viagens.pesquisar(null, StatusViagem.FINALIZADA).size());
            assertTrue(viagens.pesquisar(null, StatusViagem.EM_ANDAMENTO).isEmpty());
            for (Viagem viagem : historico) {
                assertEquals(motoristaId, viagem.getMotorista().getId().longValue());
                assertEquals(veiculoId, viagem.getVeiculo().getId().longValue());
                assertFalse(viagem.getMotorista().isAtivo());
                assertFalse(viagem.getVeiculo().isAtivo());
            }
        }
    }

    private static Viagem buscar(ViagemService viagens, long id) {
        return viagens.pesquisar(null, null).stream()
                .filter(viagem -> viagem.getId().equals(id))
                .findFirst()
                .orElseThrow();
    }
}
