# Persistência e alocação de viagens

A etapa 04 fornece a entidade, o repositório e o service para a tela de Viagens da etapa 05. Os dados permanecem no SQLite local, acessado por JPA, sem conexão com o Vianto real.

## Contrato para a tela

Criar `ViagemService` com o mesmo `BancoDados` usado pelos cadastros. Os métodos retornam entidades com motorista e veículo carregados, inclusive depois de encerrar o EntityManager da consulta.

| Operação | Parâmetros | Retorno |
|---|---|---|
| `cadastrar` | `String origem`, `String destino`, `LocalDate data`, `Long motoristaId`, `Long veiculoId` | `Viagem` em `PLANEJADA` |
| `pesquisar` | `String termo`, `StatusViagem status` | `List<Viagem>` |
| `iniciar` | `long id` | `Viagem` em `EM_ANDAMENTO` |
| `finalizar` | `long id` | `Viagem` em `FINALIZADA` |
| `cancelar` | `long id` | `Viagem` em `CANCELADA` |

`pesquisar` aceita termo nulo ou vazio para listar todas as origens/destinos e status nulo para listar todos os estados. A pesquisa ignora maiúsculas/minúsculas e retorna primeiro a data mais recente, com ID decrescente como desempate.

Origem e destino são obrigatórios, normalizados e limitados a 120 caracteres. Data e IDs de recursos existentes são obrigatórios. Planejar uma viagem ainda não ocupa recursos; é possível planejar mais de uma com os mesmos recursos. A atividade dos recursos é revalidada ao iniciar.

## Transições

| Estado atual | Iniciar | Finalizar | Cancelar |
|---|---|---|---|
| `PLANEJADA` | `EM_ANDAMENTO` | Bloqueado | `CANCELADA` |
| `EM_ANDAMENTO` | Bloqueado | `FINALIZADA` | `CANCELADA` |
| `FINALIZADA` | Bloqueado | Bloqueado | Bloqueado |
| `CANCELADA` | Bloqueado | Bloqueado | Bloqueado |

Antes de iniciar, o service consulta os recursos persistidos, verifica se estão ativos e procura separadamente conflitos de motorista e veículo. Toda essa leitura e a mudança de status acontecem no mesmo EntityManager e na mesma transação. `BancoDados.transacao` confirma somente no sucesso e faz rollback em falhas.

A ocupação é determinada pelas viagens `EM_ANDAMENTO`. Finalizar ou cancelar libera os recursos pela mudança de estado; não há outro campo de ocupação que precise ser sincronizado. Os conflitos possuem mensagens distintas em `RegraNegocioException`, prontas para serem mostradas pela tela. Falhas inesperadas de persistência devem receber um alerta de erro, como nos cadastros existentes.

O SQLite usa transações serializáveis e admite um escritor de cada vez. Em uma disputa simultânea, uma tentativa também pode falhar por bloqueio do banco e ser desfeita. A tela deve recarregar o histórico antes de uma nova tentativa. O fluxo acadêmico não usa bloqueio pessimista de linha nem JDBC direto.

## Preservação do histórico

Os relacionamentos de Viagem com Motorista e Veiculo são obrigatórios e não possuem cascata de remoção. A exclusão de um recurso vinculado a qualquer viagem, inclusive cancelada ou finalizada, é bloqueada pelo respectivo service. A mensagem orienta inativar o cadastro, operação que continua permitida.

As regras ficam no service. A tela da etapa 05 deve chamar esses métodos e atualizar sua ObservableList após as operações, apresentar as mensagens retornadas e implementar os bindings e totais previstos para ela.
