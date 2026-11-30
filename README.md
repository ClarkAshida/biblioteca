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

## Cinco situações de risco/Estudos de caso

> em construção.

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
