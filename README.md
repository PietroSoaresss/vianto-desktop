# Vianto Desktop

Trabalho final de **Linguagem de Programação III do IFRS**, desenvolvido por **Pietro Soares** e **Diogo Barbosa**.

Organizar viagens exige saber quais motoristas e veículos já estão em uso. O Vianto Desktop centraliza os cadastros, permite planejar e acompanhar as viagens e impede a dupla alocação de um recurso ao iniciar uma viagem. O histórico permanece disponível depois de fechar o aplicativo.

É um projeto acadêmico independente do Vianto real. Ele funciona localmente com dados fictícios.

## Funcionalidades

- **Motoristas** — cadastrar, pesquisar por nome, editar, ativar, inativar e excluir quando o cadastro não estiver vinculado a uma viagem.
- **Veículos** — cadastrar, pesquisar por placa, editar, ativar, inativar e excluir quando o cadastro não estiver vinculado. A placa é normalizada e tem valor único.
- **Viagens** — selecionar motorista e veículo, informar origem, destino e data, e criar a viagem como planejada. É possível iniciar, finalizar ou cancelar conforme o status.
- **Alocação** — ao iniciar, os dois recursos precisam estar ativos e disponíveis. Finalizar ou cancelar uma viagem em andamento libera os recursos. Inativar um cadastro preserva seus vínculos no histórico.
- **Histórico** — pesquisar por origem ou destino, filtrar por status e consultar os totais de viagens planejadas, em andamento, finalizadas e canceladas.

## Instalação e execução

Instale o **JDK 25** e confirme que `java -version` mostra a versão esperada. A primeira execução do Maven Wrapper baixa o Maven e as dependências. A aplicação e os testes de interface exigem uma sessão gráfica.

No Windows, rode no PowerShell:

```powershell
git clone https://github.com/PietroSoaresss/vianto-desktop.git
cd vianto-desktop
.\mvnw.cmd clean verify
.\mvnw.cmd javafx:run
```

Em Linux e macOS, use `./mvnw clean verify` e `./mvnw javafx:run` na raiz do projeto. A execução e os testes foram verificados no **Windows 11**, com **Oracle JDK 25.0.1** e **Eclipse Temurin 25.0.3+9**.

O banco é criado em **`data/vianto.sqlite`**, relativo ao diretório de execução. Para gravar em outro arquivo, configure `VIANTO_DB_PATH` antes de abrir o app. Por exemplo, no PowerShell:

```powershell
$env:VIANTO_DB_PATH = Join-Path ([IO.Path]::GetTempPath()) "vianto-demo-$([guid]::NewGuid()).sqlite"
.\mvnw.cmd javafx:run
```

Os testes usam arquivos SQLite temporários. A verificação completa no Windows com Oracle JDK 25.0.1 executou **55 testes sem falhas**. Os fluxos de integração e a conferência no Scene Builder estão registrados em [Validação das etapas de Diogo](docs/validacao-diogo.md).

## Tecnologias e estrutura

| Tecnologia | Uso |
| --- | --- |
| Java 25 | Aplicação desktop |
| JavaFX 25.0.5 e FXML | Interface e layouts editáveis no Scene Builder |
| Jakarta Persistence 3.2 e Hibernate ORM 7.4.17.Final | Mapeamento das entidades e transações |
| SQLite, driver Xerial 3.53.1.0 | Persistência local em arquivo |
| Maven Wrapper com Maven 3.9.16 | Build, testes e execução |
| JUnit Jupiter 6.0.3 | Testes de persistência, regras de negócio e interface |

Os pacotes em `src/main/java/br/edu/ifrs/vianto` separam entidades (`model`), acesso JPA (`repository`), regras de negócio (`service`) e lógica da interface (`controller`). Em `src/main/resources` ficam os FXMLs, o CSS, a logo e `META-INF/persistence.xml`. Os testes ficam em `src/test/java`.

## Modelo de classes

Cada viagem tem **um motorista e um veículo**. Cada motorista e cada veículo podem aparecer em **zero ou muitas viagens** ao longo do histórico. O bloqueio de alocação se aplica às viagens em andamento.

![Diagrama das classes Motorista, Veiculo, Viagem e StatusViagem com as cardinalidades](docs/diagrama-classes.svg)

[Fonte editável do diagrama em Graphviz DOT](docs/diagrama-classes.dot)

## Capturas do aplicativo

As imagens foram capturadas da execução do JavaFX com um banco temporário e dados fictícios.

### Motoristas

![Tabela de motoristas com filtro por nome e formulário de edição](docs/capturas/motoristas.png)

### Veículos

![Tabela de veículos com pesquisa por placa e formulário de edição](docs/capturas/veiculos.png)

### Viagens

![Formulário de criação, totais, filtros e histórico de viagens com os quatro status](docs/capturas/viagens.png)

Ao tentar iniciar outra viagem com o mesmo motorista, o aplicativo avisa que o recurso já está ocupado.

![Alerta do Vianto Desktop informando que o motorista está em outra viagem em andamento](docs/capturas/bloqueio-alocacao.png)

## Apresentação

[Roteiro da demonstração de Pietro e Diogo](docs/roteiro-video.md)
