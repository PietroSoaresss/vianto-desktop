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

## Próxima etapa

Implementar a persistência e as regras de Viagens no commit 04. A tela de Viagens será feita por Pietro no commit 05.
