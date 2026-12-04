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

## Próximo ponto de retomada

Pietro implementará a tela e o histórico de Viagens no commit 05, usando o [contrato da etapa 04](etapa04-viagens.md). A conferência completa de navegação e a validação no Scene Builder pertencem à etapa 06, depois da tela de Viagens.
