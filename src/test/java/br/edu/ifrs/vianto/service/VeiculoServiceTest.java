package br.edu.ifrs.vianto.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.edu.ifrs.vianto.model.Veiculo;
import br.edu.ifrs.vianto.repository.BancoDados;

class VeiculoServiceTest {
    @TempDir
    Path diretorioTemporario;

    private BancoDados banco;
    private VeiculoService servico;

    @BeforeEach
    void abrirBanco() throws Exception {
        banco = BancoDados.abrir(diretorioTemporario.resolve("vianto.sqlite"));
        servico = new VeiculoService(banco);
    }

    @AfterEach
    void fecharBanco() {
        banco.close();
    }

    @Test
    void cadastraPesquisaAtualizaEExcluiVeiculoPersistido() throws Exception {
        Veiculo veiculo = servico.cadastrar(" abc-1234 ", "  Van   Acadêmica ", true);
        servico.cadastrar("XYZ1D23", "Ônibus fictício", true);

        assertNotNull(veiculo.getId());
        assertEquals("ABC1234", veiculo.getPlaca());
        assertEquals("Van Acadêmica", veiculo.getModelo());

        servico.atualizar(veiculo.getId(), "ABC1D23", "Van escolar", false);
        banco.close();
        banco = BancoDados.abrir(diretorioTemporario.resolve("vianto.sqlite"));
        servico = new VeiculoService(banco);

        Veiculo recuperado = servico.pesquisar("abc-1d").getFirst();
        assertEquals(veiculo.getId(), recuperado.getId());
        assertEquals("Van escolar", recuperado.getModelo());
        assertFalse(recuperado.isAtivo());

        servico.excluir(veiculo.getId());
        assertEquals(List.of("XYZ1D23"), placas(servico.pesquisar(null)));
        assertThrows(RegraNegocioException.class, () -> servico.excluir(veiculo.getId()));
    }

    @Test
    void pesquisaPorPlacaNormalizadaEOrdenaResultados() {
        servico.cadastrar("XYZ1234", "Ônibus", true);
        servico.cadastrar("ABC1D23", "Van", true);
        servico.cadastrar("ABC1234", "Carro", false);

        assertEquals(List.of("ABC1234", "ABC1D23"), placas(servico.pesquisar(" a b c- ")));
        assertEquals(List.of("ABC1D23"), placas(servico.pesquisar("1d")));
        assertEquals(List.of("ABC1234", "ABC1D23", "XYZ1234"), placas(servico.pesquisar(null)));
    }

    @Test
    void rejeitaCamposInvalidosSemGravar() {
        RegraNegocioException semPlaca = assertThrows(RegraNegocioException.class,
                () -> servico.cadastrar(null, "Van", true));
        RegraNegocioException semModelo = assertThrows(RegraNegocioException.class,
                () -> servico.cadastrar("ABC1234", "  ", true));

        for (String placa : List.of("123ABCD", "AB12345", "ABC12D3", "ABC12345", "ÁBC1234")) {
            assertThrows(RegraNegocioException.class, () -> servico.cadastrar(placa, "Van", true));
        }
        assertThrows(RegraNegocioException.class,
                () -> servico.cadastrar("ABC1234", "M".repeat(121), true));

        assertEquals("Informe a placa do veículo.", semPlaca.getMessage());
        assertEquals("Informe o modelo do veículo.", semModelo.getMessage());
        assertTrue(servico.pesquisar("").isEmpty());
    }

    @Test
    void bloqueiaPlacaDuplicadaNoCadastroENaEdicao() {
        Veiculo primeiro = servico.cadastrar("ABC1234", "Van", true);
        Veiculo segundo = servico.cadastrar("DEF1G23", "Ônibus", true);

        RegraNegocioException duplicada = assertThrows(RegraNegocioException.class,
                () -> servico.cadastrar(" abc-1234 ", "Outro", true));
        assertEquals("A placa ABC1234 já pertence a um veículo cadastrado.", duplicada.getMessage());

        assertThrows(RegraNegocioException.class,
                () -> servico.atualizar(segundo.getId(), "ABC1234", "Alterado", false));
        Veiculo preservado = servico.pesquisar("DEF").getFirst();
        assertEquals("Ônibus", preservado.getModelo());
        assertTrue(preservado.isAtivo());

        servico.atualizar(primeiro.getId(), "abc-1234", "Van", false);
        assertEquals(2, servico.pesquisar("").size());
    }

    @Test
    void naoAtualizaVeiculoInexistenteNemAlteraDadosComEntradaInvalida() {
        Veiculo veiculo = servico.cadastrar("ABC1234", "Van", true);

        assertThrows(RegraNegocioException.class,
                () -> servico.atualizar(9999, "DEF1234", "Ônibus", true));
        assertThrows(RegraNegocioException.class,
                () -> servico.atualizar(veiculo.getId(), "INVALIDA", "Alterado", false));

        Veiculo preservado = servico.pesquisar("").getFirst();
        assertEquals("ABC1234", preservado.getPlaca());
        assertEquals("Van", preservado.getModelo());
        assertTrue(preservado.isAtivo());
    }

    private static List<String> placas(List<Veiculo> veiculos) {
        return veiculos.stream().map(Veiculo::getPlaca).toList();
    }
}
