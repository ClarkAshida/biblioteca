# 📚 Biblioteca CLI

Gestão de acervo físico e digital, empréstimos, reservas e salas de estudo pelo terminal.

![Java 21](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge)
![Maven Wrapper](https://img.shields.io/badge/Maven-Wrapper-C71A36?style=for-the-badge&logo=apachemaven&logoColor=white)
![JDBC](https://img.shields.io/badge/JDBC-007396?style=for-the-badge)
![H2](https://img.shields.io/badge/H2-Database-09476B?style=for-the-badge)
![JUnit 5](https://img.shields.io/badge/JUnit-5-25A162?style=for-the-badge&logo=junit5&logoColor=white)

- **Disciplina:** Linguagem de Programação II — Unidade 03
- **Professor:** Jerffeson Gomes Dutra
- **Repositório:** [ClarkAshida/biblioteca](https://github.com/ClarkAshida/biblioteca)

### Equipe

| Nome completo                                 | Matrícula   |
| :-------------------------------------------- | :---------: |
| Alex Eduardo Nascimento da Apresentacao        | 20250066518 |
| Flávio Alexandre Orrico Severiano              | 20250025696 |
| João Paulo Silva de Paiva                      | 20250065510 |
| Jose Mario Nobrega Jales Dantas                | 20250051041 |
| Vinicius Kauã Gomes da Silva                   | 20250035404 |

## Sumário

- [Execução e primeiro acesso](#execução-e-primeiro-acesso)
- [Funcionalidades e perfis](#funcionalidades-e-perfis)
- [Regras de negócio](#regras-de-negócio)
- [Orientação a objetos](#orientação-a-objetos)
- [Cinco situações de risco](#cinco-situações-de-risco)
- [Regras não implementadas](#regras-não-implementadas)
- [Documentos](#documentos)

## Execução e primeiro acesso

Instale **JDK 21 ou superior**, configure `JAVA_HOME` e execute pela raiz do projeto. A primeira execução precisa de internet para baixar Maven e dependências; não é necessário instalar Maven ou um servidor de banco separadamente.

| Ação | Windows — PowerShell | Linux/macOS |
| --- | --- | --- |
| Executar | `.\mvnw.cmd compile exec:java` | `sh ./mvnw compile exec:java` |
| Testar | `.\mvnw.cmd test` | `sh ./mvnw test` |

No IntelliJ, importe o `pom.xml`, selecione JDK 21 ou superior e execute `com.imd.Main`.

### Contas de demonstração

A seed cria **5 usuários, 5 livros com 10 exemplares, 3 e-books e 3 salas com equipamentos e horários**. Empréstimos, multas e reservas são criados pelo uso do sistema.

| Tipo | E-mail | Senha |
| --- | --- | --- |
| Bibliotecário | `admin@biblioteca.com` | `admin123` |
| Aluno | `flavio@gmail.com` | `flavio123` |
| Aluno | `ana@biblioteca.com` | `aluno123` |
| Professor | `carlos@biblioteca.com` | `professor123` |
| Bibliotecária | `marina@biblioteca.com` | `biblio123` |

### Persistência e reset

O H2 salva os dados em `data/biblioteca.mv.db`, mantendo-os entre execuções. A conexão é definida em [`banco.properties`](src/main/resources/banco.properties).

Para recomeçar, **encerre a aplicação** e execute no PowerShell:

```powershell
Remove-Item -LiteralPath .\data\biblioteca.mv.db
.\mvnw.cmd compile exec:java
```

Isso apaga os cadastros e históricos locais. Na abertura seguinte, o esquema e os exemplos são recriados.

## Funcionalidades e perfis

- **Leitor — aluno ou professor:** consulta acervo e salas, realiza empréstimos para si, consulta e renova seus empréstimos e gerencia suas reservas e acessos digitais.
- **Bibliotecário:** também gerencia cadastros, realiza empréstimos para outros leitores, registra devoluções físicas, quita multas, revoga acessos digitais e gera relatórios.

O bibliotecário acumula permissões de leitor. Alunos e professores podem receber o perfil adicional de bibliotecário, mantendo suas regras de empréstimo.

| Nº | Funcionalidade |
| --- | --- |
| 01 | Login, logout e controle de permissões |
| 02 | CRUD de usuários e concessão do perfil de bibliotecário |
| 03 | CRUD de livros físicos e e-books |
| 04 | Cadastro, consulta e exclusão de exemplares; gestão das licenças digitais |
| 05 | CRUD de salas e gestão de equipamentos e horários |
| 06 | Consulta de disponibilidade de materiais considerando o leitor e a fila |
| 07 | Empréstimo de exemplar físico |
| 08 | Empréstimo digital com consumo de licença |
| 09 | Devolução física com apuração de multa progressiva |
| 10 | Encerramento e revogação de acesso digital |
| 11 | Renovação conforme perfil, estado, multas e fila |
| 12 | Consulta de empréstimos e multas; quitação de multa |
| 13 | Solicitação de reserva de material e consulta da fila |
| 14 | Cancelamento de reserva e liberação ao próximo leitor |
| 15 | Consulta de disponibilidade e reserva de sala por data e intervalo |
| 16 | Check-in, check-out e cancelamento de reserva de sala |
| 17 | Processamento automático de vencimentos de acessos e reservas |
| 18 | Relatórios por período: atrasos/multas, ocupação de salas e utilização de e-books |

Os itens 06–18 envolvem consultas, regras ou interação entre classes além do CRUD básico.

## Regras de negócio

### Limites e prazos

| Tipo de leitor | Limite de empréstimos ativos | Prazo e extensão por renovação |
| --- | :---: | :---: |
| Aluno | 3 | 15 dias |
| Professor | 5 | 30 dias |
| Bibliotecário cadastrado como tipo próprio | 3 | 15 dias |

O limite considera materiais físicos e digitais em conjunto. A renovação acrescenta o prazo do leitor à data prevista atual.

### Regras implementadas

1. Novos empréstimos respeitam o limite e o prazo do tipo de leitor.
2. Multas pendentes bloqueiam novos empréstimos e renovações.
3. Um exemplar não pode ter dois empréstimos ativos simultâneos.
4. Empréstimos digitais não podem ultrapassar o número de licenças.
5. A multa física é apurada na devolução: R$ 1 no primeiro dia de atraso, R$ 2 no segundo e assim por diante. O acumulado é `dias × (dias + 1) ÷ 2`: três dias geram R$ 6.
6. E-books vencidos têm o acesso encerrado e a licença liberada, sem multa. Livros físicos continuam emprestados até a devolução.
7. Reservas de material seguem a ordem de solicitação, com ID como desempate. Cada oportunidade de retirada dura 24 horas; ao vencer, passa ao próximo leitor.
8. Unidades destinadas a reservas disponíveis não podem ser emprestadas a terceiros. Devoluções e novas unidades disponíveis atualizam a fila.
9. Outro leitor na fila ativa bloqueia a renovação. Empréstimos encerrados não podem ser renovados nem encerrados novamente.
10. Não é permitido duplicar reserva ativa do mesmo material, reservar material já emprestado ao próprio leitor ou reservar quando há unidade livre para empréstimo.
11. Licenças não podem ser reduzidas abaixo das utilizadas e reservadas. O último exemplar não pode ser excluído isoladamente, nem uma unidade comprometida com reserva disponível.
12. A exclusão de materiais ou exemplares é recusada se violar vínculos persistidos com empréstimos ou reservas.
13. Reservas de sala devem respeitar os horários cadastrados e a permanência máxima, sem sobreposição na mesma sala ou conflito de horários para o leitor.
14. O check-in exige reserva do próprio leitor, na data correta, até 15 minutos antes ou depois do início e antes do fim do intervalo.
15. Reserva de sala em uso não pode ser cancelada: deve ser finalizada por check-out ou pela rotina de limite de utilização.
16. Operações administrativas são restritas ao bibliotecário; leitores não podem consultar ou renovar empréstimos de terceiros.

Os vencimentos são processados na abertura e a cada 30 segundos enquanto a aplicação está aberta. Com ela fechada, os prazos persistidos são reavaliados na próxima inicialização.

## Orientação a objetos

O pacote `model` contém **22 classes de domínio**, sem contar enums, serviços, telas, repositórios ou infraestrutura. As entidades usam atributos privados e operações de negócio; as coleções expostas impedem alteração direta das listas internas.

### Polimorfismo

| Hierarquia do projeto | Comportamento específico |
| --- | --- |
| `Material` → `LivroFisico` / `EBook` | Disponibilidade e empréstimo por exemplar livre ou licença digital |
| `Leitor` → `Aluno` / `Professor` | Limites e prazos diferentes para o mesmo fluxo de empréstimo |
| `Emprestimo` → `EmprestimoFisico` / `EmprestimoEbook` | Encerramento físico com possível multa ou digital com liberação de licença, sem multa |

### Estados dinâmicos

```text
Empréstimo físico:  ATIVO → DEVOLVIDO
Empréstimo digital: ATIVO → DEVOLVIDO | EXPIRADO | REVOGADO
Multa:             PENDENTE → PAGA
Reserva material:  AGUARDANDO → DISPONIVEL → CONCLUIDA | EXPIRADA
                   AGUARDANDO | DISPONIVEL → CANCELADA
Reserva de sala:   RESERVADA → EM_USO → FINALIZADA
                   RESERVADA → CANCELADA | EXPIRADA
```

As operações validam o estado antes da transição. Ao emprestar material reservado, `EmprestimoMultaService` coordena leitor, material, exemplar/licença e reserva, gravando o conjunto na mesma transação. Uma falha provoca rollback.

A organização segue **console → serviços → repositórios JDBC → H2**, com os modelos representando o domínio. Exceções próprias, como `AcessoNegadoException`, `ReservaInvalidaException` e `OperacaoInvalidaException`, representam recusas de negócio e são tratadas no console.

## Cinco situações de risco

1. Listagem lenta do acervo com muitas leituras.

   Situação: Dezenas de leitores consultam o acervo ao mesmo tempo.
   
   Problema: Para cada material listado, `AcervoService.disponivelPara()` abre uma transação, processa expirações e recarrega exemplares e reservas do banco. Uma simples consulta acaba escrevendo no banco.
   Impacto: O tempo da listagem cresce com o tamanho do acervo, e as consultas disputam o banco com empréstimos e devoluções.
   
   MItigação: cache em memória da lista de materiais, com validade curta e invalidado sempre que o acervo muda (cadastro, edição, exclusão, empréstimo, devolução). A decisão de emprestar nunca usa o cache e sempre confere o banco. O tratamento de vencimentos fica só na RotinasBiblioteca, fora da consulta.
   
   Classes: `AcervoService`, `AcervoRepository`, `ReservaMaterialService`, `RotinasBiblioteca`.

2. Empréstimo duplicado e disputa pelo último exemplar.

   Situação: O leitor confirma o mesmo empréstimo duas vezes seguidas enquanto outro leitor disputa o último exemplar do mesmo livro.
   
   Problema: `EmprestimoMultaService.emprestar()` não confere se o leitor já tem aquele material ativo. Além disso, a marcação do exemplar como emprestado não verifica se ele ainda estava livre, e o contador de licenças do e-book é gravado a partir de um valor lido antes.
   
   Impacto: O mesmo leitor consome dois exemplares do título, dois leitores recebem o mesmo exemplar e o contador de licenças fica errado.
   
   Mitigação: recusar empréstimo duplicado do mesmo material pelo mesmo leitor, e fazer a marcação do exemplar e da licença de forma condicional (só se ainda estiverem disponíveis), conferindo se a alteração realmente ocorreu. Caso contrário, lançar uma exceção própria, como `ExemplarIndisponivelException` ou `LicencaIndisponivelException`.
   
   Classes: `EmprestimoMultaService`, `LivroFisico`, `Exemplar`, `EBook`, `EmprestimoRepository`.

3. Monolito e evolução para microsserviços.

   Situação: O sistema cresce (mais unidades, mais leitores, relatórios pesados) e precisa escalar partes separadamente.
   
   Problema: tudo roda em um único processo, com banco H2 em arquivo que aceita uma só aplicação conectada. Os módulos criam uns aos outros diretamente: `AcervoService` instancia o `ReservaMaterialService`, e `ConsoleBiblioteca` monta todos os services. Uma mesma transação atravessa acervo, empréstimos e reservas.
   
   Impacto: Não dá para rodar várias instâncias nem escalar só o acervo. Uma tarefa pesada como `processarPendencias()`, que varre todos os empréstimos, deixa o sistema inteiro lento, e extrair um módulo exigiria reescrever classes.
   
   Mitigação: Separar primeiro as partes mais independentes, como as salas (`SalaService`) e os relatórios, em serviços próprios que se comunicam por API. O acervo, os empréstimos e as reservas continuam juntos, porque `EmprestimoMultaService.emprestar()` precisa que os três mudem na mesma transação. Antes disso, os módulos devem depender de interfaces em vez de se criarem uns aos outros.
   
   Classes: `ConsoleBiblioteca`, `AcervoService`, `EmprestimoMultaService`, `SalaService`, `RotinasBiblioteca`.

4. Escalada de privilégios e conta que muda de situação.
   
   Situação: um aluno se forma, um professor deixa a universidade ou um bibliotecário é desligado. A pessoa continua com a senha e, no caso do bibliotecário, com o perfil que recebeu.
   
   Problema: Usuario não tem estado da conta (ativa, suspensa, desligada), então o sistema confia só no perfil. O `UsuarioService` consegue conceder o perfil de bibliotecário, mas não revogá-lo. O `AutenticacaoService` guarda o usuário carregado no login, e `temPermissao()` continua valendo mesmo que o perfil mude no banco depois. Além disso, a autorização de AcervoService e SalaService está só nas telas, e `listarReservasPorUsuario()` aceita o ID de qualquer pessoa.
   
   Impacto: um ex-aluno continua pegando livros e acumulando multas que ninguém cobra. Um ex-bibliotecário mantém acesso a cadastro, multas e relatórios. Quem escrever outra interface (por exemplo, web) sobre os services herda as brechas, porque eles não se protegem sozinhos. Um leitor pode consultar as reservas de outro.
   
   Mitigação: adicionar um estado de conta em Usuario, checado no login e em cada operação, de modo que conta desligada ou suspensa perde todas as permissões, seja qual for o perfil. Criar a revogação de perfil. Revalidar as permissões no banco nas operações sensíveis, em vez de confiar no objeto carregado no login. Mover a checagem de permissão para dentro dos services, para que a autorização não dependa da tela, e restringir as consultas por ID ao próprio usuário, a menos que ele tenha permissão de gestão.
   
   Classes: `Usuario`, `UsuarioService`, `AutenticacaoService`, `AcervoService`, `SalaService`.

5. Pico de escrita no início do semestre.

   Situação: na primeira semana de aula e na véspera de provas, centenas de alunos emprestam livros e reservam salas ao mesmo tempo.

   Problema: todas as operações de escrita de sala (reservar, check-in, check-out, cancelar, expirar) passam por um bloqueio único (`controle_operacoes`), mesmo quando envolvem salas diferentes. A cada uma delas, `sincronizarStatus()` reescreve o status de todas as salas. Do lado dos empréstimos, `processarPendencias()` varre todos os empréstimos antes de cada operação, e a `RotinasBiblioteca` repete isso a cada 30 segundos, disputando o mesmo bloqueio. Além disso, o banco H2 em arquivo aceita um único processo.

   Impacto: a fila de operações cresce junto com o número de usuários, e cada escrita fica mais lenta quanto maior o sistema. No balcão, o atendimento trava justamente nos horários de maior movimento.

   Mitigação: trocar o bloqueio global por um bloqueio só na sala afetada (o FOR UPDATE da linha da sala já existe) e atualizar apenas o status dessa sala. Tirar a varredura de vencimentos do caminho de cada operação e deixá-la na rotina periódica, consultando só o que realmente venceu. Reaproveitar conexões com um pool. Em escala maior, migrar para um banco servidor e dividir as escritas por unidade ou campus (cada uma com seu banco), com uma fila para absorver os picos. Para comprovar o ganho, rodar um teste de carga simulando muitos usuários simultâneos, antes e depois.

   Classes: `SalaRepository`, `SalaService`, `EmprestimoMultaService`, `RotinasBiblioteca`, `ReservaSala`.
   
   
## Regras não implementadas

Possibilidades de evolução identificadas, **não disponíveis na versão atual**:

| Regra proposta | Comportamento atual |
| --- | --- |
| Limitar renovações consecutivas de um empréstimo | Valida estado, multa e fila, mas não conta renovações. |
| Bloquear novos empréstimos por livro físico vencido, antes da devolução | O bloqueio depende de multa pendente registrada na devolução. |
| Suspender temporariamente leitores após faltas repetidas em reservas de sala | A reserva expira sem penalidade acumulada. |
| Limitar participantes de uma reserva à capacidade da sala | A capacidade é cadastrada e exibida; não há lista de participantes. |

## Documentos

- [Enunciado do trabalho](docs/trabalho.pdf)
- [Requisitos do sistema](docs/requisitos.md)
- [Diagrama de classes](docs/diagrama_biblioteca.png)
