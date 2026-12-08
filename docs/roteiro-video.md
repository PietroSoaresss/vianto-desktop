# Roteiro do vídeo do Vianto Desktop

**Duração prevista: 4 min 50 s.** Pietro e Diogo aparecem e falam na gravação. Durante a demonstração, compartilhem a janela do aplicativo com a câmera de quem estiver explicando visível.

## Preparação

- Usem o mesmo arquivo SQLite temporário antes e depois de reabrir o app. No PowerShell, atribuam `VIANTO_DB_PATH` uma vez e repitam `.\mvnw.cmd javafx:run` no mesmo terminal.
- Usem nomes, identificações e placas fictícios. Deixem prontos um motorista ativo e dois veículos ativos para a demonstração de alocação. Usem cadastros novos e sem vínculo para demonstrar exclusão.
- Abram o [diagrama de classes](diagrama-classes.svg) em outra janela e deixem o terminal pronto para a reabertura. Cortem apenas o tempo de espera do Maven, mantendo visível o fechamento e a execução novamente.

## Demonstração

| Tempo | Quem | O que falar e mostrar |
| --- | --- | --- |
| 0:00–0:25 | Pietro | Apresentar a dupla e o trabalho do IFRS. Explicar que é fácil alocar duas vezes um recurso quando não há um controle central. Abrir o Vianto Desktop e mostrar a navegação. |
| 0:25–1:35 | Pietro | Passar por Motoristas e Veículos. Criar, pesquisar, editar ou inativar e excluir um exemplo sem vínculo em cada tela. Mostrar a pesquisa por nome e placa e comentar que a placa é normalizada e única. |
| 1:35–2:05 | Diogo | Mostrar o diagrama. Explicar que cada viagem liga exatamente um motorista e um veículo e que ambos podem aparecer em várias viagens no histórico. |
| 2:05–3:40 | Diogo | Em Viagens, cadastrar dois trajetos com o mesmo motorista e veículos diferentes. Iniciar o primeiro e tentar iniciar o segundo. Mostrar o alerta e a segunda viagem ainda planejada. Finalizar a primeira e iniciar a segunda para mostrar a liberação do motorista. Cancelar a segunda e mostrar os estados no histórico. |
| 3:40–4:30 | Diogo | Fechar a janela, reabrir a aplicação com o mesmo SQLite e voltar a Viagens. Pesquisar um dos trajetos, filtrar por status e apontar os vínculos e estados recuperados. |
| 4:30–4:50 | Pietro e Diogo | Concluir com o ganho do controle de alocação e mostrar onde encontrar o código, as instruções de execução e os testes no repositório. |

Depois de gravar, confiram o áudio dos dois, a duração e a leitura do alerta na tela. Quando o vídeo real estiver disponível como **não listado** no YouTube, Diogo acrescenta o link ao README no commit 08.
