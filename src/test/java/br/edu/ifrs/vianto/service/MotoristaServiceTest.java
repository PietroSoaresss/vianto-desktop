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

import br.edu.ifrs.vianto.model.Motorista;
import br.edu.ifrs.vianto.repository.BancoDados;

class MotoristaServiceTest {
    @TempDir
    Path diretorioTemporario;

    private BancoDados banco;
    private MotoristaService servico;

    @BeforeEach
    void abrirBanco() throws Exception {
        banco = BancoDados.abrir(diretorioTemporario.resolve("vianto.sqlite"));
        servico = new MotoristaService(banco);
    }

    @AfterEach
    void fecharBanco() {
        banco.close();
    }

    @Test
    void cadastraPesquisaAtualizaEExcluiMotoristaPersistido() throws Exception {
        Motorista ana = servico.cadastrar("  Ana   Souza ", " mot-001 ", true);
        servico.cadastrar("Bruno Lima", "MOT-002", true);

        assertNotNull(ana.getId());
        assertEquals("Ana Souza", ana.getNome());
        assertEquals("MOT-001", ana.getIdentificacao());

        servico.atualizar(ana.getId(), "Ana Souza Pereira", "MOT-001", false);

        banco.close();
        banco = BancoDados.abrir(diretorioTemporario.resolve("vianto.sqlite"));
        servico = new MotoristaService(banco);

        Motorista recuperada = servico.pesquisar("pereira").getFirst();
        assertEquals(ana.getId(), recuperada.getId());
        assertEquals("Ana Souza Pereira", recuperada.getNome());
        assertFalse(recuperada.isAtivo());

        servico.excluir(ana.getId());

        assertEquals(List.of("Bruno Lima"), nomes(servico.pesquisar("")));
        assertThrows(RegraNegocioException.class, () -> servico.excluir(ana.getId()));
    }

    @Test
    void pesquisaPorNomeIgnorandoMaiusculasEOrdenaAlfabeticamente() {
        servico.cadastrar("Érica Matos", "MOT-003", true);
        servico.cadastrar("bruno Silva", "MOT-002", true);
        servico.cadastrar("Álvaro Silva", "MOT-001", true);
        servico.cadastrar("Carla Dias", "MOT-004", true);

        assertEquals(List.of("Álvaro Silva", "bruno Silva"), nomes(servico.pesquisar(" SILVA ")));
        assertEquals(List.of("Érica Matos"), nomes(servico.pesquisar("éRI")));
        assertEquals(List.of("Álvaro Silva", "bruno Silva", "Carla Dias", "Érica Matos"),
                nomes(servico.pesquisar(null)));
    }

    @Test
    void rejeitaCamposInvalidosSemGravar() {
        var semNome = assertThrows(RegraNegocioException.class, () -> servico.cadastrar("   ", "MOT-001", true));
        var semIdentificacao = assertThrows(RegraNegocioException.class, () -> servico.cadastrar("Ana", null, true));
        assertThrows(RegraNegocioException.class, () -> servico.cadastrar("A".repeat(121), "MOT-001", true));
        assertThrows(RegraNegocioException.class, () -> servico.cadastrar("Ana", "M".repeat(31), true));

        assertEquals("Informe o nome do motorista.", semNome.getMessage());
        assertEquals("Informe a identificação do motorista.", semIdentificacao.getMessage());
        assertTrue(servico.pesquisar("").isEmpty());
    }

    @Test
    void bloqueiaIdentificacaoDuplicadaNoCadastroENaEdicao() {
        Motorista ana = servico.cadastrar("Ana Souza", "MOT-001", true);
        Motorista bruno = servico.cadastrar("Bruno Lima", "MOT-002", true);

        var duplicada = assertThrows(RegraNegocioException.class,
                () -> servico.cadastrar("Outra Ana", "mot-001", true));
        assertEquals("A identificação MOT-001 já pertence a Ana Souza.", duplicada.getMessage());

        assertThrows(RegraNegocioException.class,
                () -> servico.atualizar(bruno.getId(), "Bruno Lima", "MOT-001", true));
        assertEquals("MOT-002", servico.pesquisar("bruno").getFirst().getIdentificacao());

        servico.atualizar(ana.getId(), "Ana Souza", "MOT-001", false);
        assertEquals(2, servico.pesquisar("").size());
    }

    private static List<String> nomes(List<Motorista> motoristas) {
        return motoristas.stream().map(Motorista::getNome).toList();
    }
}
