# Validação das etapas de Diogo

## Ambiente

Validação em Windows 11, com Eclipse Temurin **JDK 25.0.3+9** e Maven **3.9.16**, executado pelo Maven Wrapper do projeto. Todos os dados dos testes são fictícios e usam arquivos SQLite temporários criados pelo JUnit, fora do banco local da aplicação.

## Etapa 03 veículos

Comando executado em 04/12/2026:

```powershell
.\mvnw.cmd --batch-mode --no-transfer-progress "-Dtest=VeiculoServiceTest,VeiculoControllerTest" test
```

Resultado: **9 testes, nenhuma falha, nenhum erro e nenhum teste ignorado**.

- Cinco testes de service cobrem cadastro, ID gerado, normalização das placas antiga e Mercosul, pesquisa, ordenação, edição, inativação, exclusão e recuperação após reabrir o SQLite. Validam campos inválidos, registros inexistentes, limites e duplicidade no cadastro e na edição, preservando os dados em falhas.
- Quatro testes JavaFX carregam o FXML real e exercitam a navegação para Veículos, CRUD na tela, atualização da lista e dos bindings, pesquisa, alertas de validação/duplicidade/sucesso, confirmação e cancelamento de exclusão. Cobrem também limpeza do formulário após excluir entre vários registros e cadastro fora do filtro atual.

Os testes de interface usam o toolkit JavaFX nativo e precisam de sessão gráfica. Não exigem TestFX nem bibliotecas adicionais. O FXML contém somente componentes JavaFX padrão, com IDs e handlers declarados para edição no Scene Builder; a abertura no editor será conferida na etapa 06 quando ele estiver disponível.

O código novo foi conferido sem comentários. O histórico de Pietro foi preservado, e seus testes existentes não foram executados nesta rodada.

## Etapa 04 viagens e alocação

Comando executado em 04/12/2026:

```powershell
.\mvnw.cmd --batch-mode --no-transfer-progress "-Dtest=VeiculoServiceTest,VeiculoControllerTest,ViagemServiceTest" verify
```

Resultado: **41 testes, nenhuma falha, nenhum erro e nenhum teste ignorado**, com geração do JAR em `target/vianto-desktop-1.0.0-SNAPSHOT.jar`. Desses, 32 são os casos de Viagens e nove são os testes de Veículos repetidos para verificar a integração das regras de histórico com o cadastro.

Os casos de Viagens cobrem:

- Cadastro em `PLANEJADA`, ID gerado, vínculos obrigatórios e validação dos campos e dos recursos existentes.
- Pesquisa por origem ou destino e filtro de status.
- Mais de uma viagem planejada com os mesmos recursos, sem reservar a frota antecipadamente.
- Conflito de motorista com veículos diferentes e conflito de veículo com motoristas diferentes.
- Revalidação separada de motorista e veículo inativados depois do planejamento.
- Matriz das 12 combinações entre os quatro estados e as três operações, com as transições permitidas e os bloqueios.
- Liberação dos dois recursos ao finalizar ou cancelar uma viagem em andamento. Cancelar outra viagem apenas planejada não libera um recurso ainda ocupado.
- Bloqueio da exclusão de recursos vinculados nos quatro estados, permitindo inativação e preservando as relações.
- Rollback de uma alteração já enviada ao SQLite com `flush`, seguido de consulta que confirma a preservação do estado original.
- Recuperação do histórico e dos vínculos depois de fechar e reabrir o banco.
- Duas tentativas simultâneas, com duas instâncias de BancoDados no mesmo arquivo SQLite, disputando separadamente motorista e veículo. Em cada caso, somente uma inicia; a outra mantém `PLANEJADA`. Depois de finalizar a vencedora, a pendente consegue iniciar.

O acesso a dados continua por JPA, e a revalidação e a alteração de status acontecem na mesma transação. Nenhum novo comentário foi incluído no código. Os testes existentes de Pietro não foram executados nesta rodada.

## Etapa 06 fluxo completo e persistência

A validação de 07/12/2026 parte da etapa 05 integrada em `7f82750`, de Pietro. O ambiente permaneceu Windows 11, Eclipse Temurin **JDK 25.0.3+9** e Maven Wrapper **3.9.16**.

Comando executado:

```powershell
.\mvnw.cmd --batch-mode --no-transfer-progress "-Dtest=FluxoAplicacaoTest,FluxoFrotaTest,VeiculoControllerTest,VeiculoServiceTest,ViagemServiceTest" verify
```

Resultado: **47 testes, nenhuma falha, nenhum erro e nenhum teste ignorado**, com geração do JAR. São os 41 casos anteriores de Diogo e seis novos testes de integração. As classes de testes de Pietro não foram executadas.

| Classe nova | Casos | Validação observada |
|---|---|---|
| `FluxoAplicacaoTest` | 4 | Navegação real a partir do FXML principal; cadastro pelas telas de Motoristas e Veículos; criação, início e finalização de viagem; pesquisa e filtro de status; binding de Criar viagem com cada recurso ausente; listas e totais atualizados; alertas de validação, conflito, transição inválida, sucesso e proteção do histórico; inativação e revalidação; fechamento/reabertura do banco e da janela com recuperação do histórico. |
| `FluxoFrotaTest` | 2 | Fluxos encadeados de service com SQLite temporário; conflitos separados de motorista e veículo depois de fechar/reabrir o banco; finalização/cancelamento e reutilização da frota; recuperação de IDs, estados e vínculos em outro reinício; inativação, reativação e bloqueio da exclusão de vinculados. |

O teste de interface usa `FXMLLoader`, os Controllers e services reais, uma janela JavaFX e respostas aos Alerts. Não usa mocks nem acessa o banco local da aplicação. Na reabertura, fecha o EntityManagerFactory e cria novos services e nova janela a partir do mesmo arquivo SQLite temporário.

### Falha corrigida

O primeiro teste de regressão encontrou campos preenchidos após clicar em **Novo** em Motoristas quando não havia linha selecionada. O Controller agora limpa explicitamente o formulário nesse caso, ao excluir e ao salvar um motorista que não pertence ao filtro de pesquisa atual. O teste verifica também que o registro salvo permanece na listagem após remover o filtro e que a exclusão entre vários cadastros limpa a seleção e o formulário e desabilita Excluir.

### Conferência no Scene Builder

Foi utilizado o **Scene Builder 26.0.0** instalado em `C:\Users\Diogo\AppData\Local\SceneBuilder\SceneBuilder.exe`. Os arquivos `motoristas.fxml`, `veiculos.fxml` e `viagens.fxml` foram abertos no editor, com a hierarquia e o formulário carregados, sem erro de abertura. Os fontes FXML não foram regravados pelo editor.

As regras dos Controllers e os bindings são executados nos testes JavaFX; a abertura no Scene Builder verifica o carregamento para edição. As capturas finais para o README e o diagrama pertencem à etapa 07.

## Próximo ponto de retomada

Pietro retoma no commit 07, para README, diagrama, capturas reais e roteiro do vídeo. Diogo retoma no 08 depois da integração do 07 e com a URL real do vídeo. O vídeo não foi publicado e nada foi enviado ao Moodle nesta validação.
