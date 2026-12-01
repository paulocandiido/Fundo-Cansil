# Aula 15 — Testes, TDD e cobertura no Fundo Cansil

## Escopo e auditoria

A aula foi aplicada à suíte existente, mantendo os contratos das aulas 13 e 14 e a proteção do último administrador ativo. O cadastro usa e-mail e CPF; os exemplos de `username` do material foram adaptados a essa identidade.

O Maven descobre os testes JUnit 5. Testes unitários verificam regras sem iniciar a aplicação; os de integração usam Spring, MockMvc, segurança, H2 e Liquibase. MockMvc não abre um servidor HTTP real. As conferências pelo Docker complementam esses testes, sem equivaler a uma suíte E2E automatizada de navegador.

Na primeira entrega, em 15/11/2026, a linha de base executou 225 casos: 224 aprovados e um teste opcional de migração PostgreSQL não executado por ausência da configuração externa descartável. A suíte daquela entrega evoluiu para 336 casos, com 335 aprovados, a mesma condição opcional e nenhuma falha ou erro. A ampliação de 17/11/2026 passou a 459 casos; as medições e os cenários adicionais estão na seção correspondente abaixo.

`LocalUserDetailsServiceTest`, em `com.erp.qualitascareapi`, permanece identificado como teste externo: usa classes locais de teste e não exercita a produção do Fundo Cansil. Foi preservado conforme a orientação do material; sua aprovação não acrescenta cobertura de produção. A contagem de testes não foi usada como substituto da medição.

## JaCoCo e critérios de aprovação

O `pom.xml` configura JaCoCo 0.8.15 com:

- `prepare-agent`: instrumentação durante a execução dos testes;
- `report` na fase `verify`: relatórios HTML, XML e CSV;
- `check` na fase `verify`: piso atual de **95% de linhas e 95% de ramos**, no conjunto completo das classes de produção; a entrega inicial de 15/11/2026 utilizou o piso de 80%;
- `append=false`: cada execução da JVM de testes começa seus próprios dados de cobertura, evitando aproveitar dados de uma execução anterior.

Não foram adicionadas exclusões, filtros de classes ou reduções de limites. A análise contém 109 classes de produção, tanto na base quanto na evolução. A mudança de 535 para 541 ramos decorre das validações acrescentadas ao código.

| Métrica | Base coberta/total | Base | Evolução local coberta/total | Evolução local |
| --- | ---: | ---: | ---: | ---: |
| Instruções | 6.275 / 6.906 | 90,86% | 6.568 / 6.949 | 94,52% |
| Linhas | 939 / 1.032 | 90,99% | 977 / 1.039 | 94,03% |
| Ramos | 363 / 535 | 67,85% | 462 / 541 | 85,40% |
| Métodos | 423 / 471 | 89,81% | 430 / 472 | 91,10% |

Os números são medições do backend Java deste projeto. JaCoCo não mede o Angular. Cobertura informa execução; as asserções e os cenários dão evidência da correção dos comportamentos exercitados.

Os arquivos [baseline-resumo.json](evidencias-aula15/baseline-resumo.json), [baseline-jacoco.csv](evidencias-aula15/baseline-jacoco.csv), [evolucao-resumo.json](evidencias-aula15/evolucao-resumo.json) e [evolucao-jacoco.csv](evidencias-aula15/evolucao-jacoco.csv) preservam os resultados.

## Comportamentos acrescentados aos testes

| Classe de teste | Proteção acrescentada | Dublês e justificativa |
| --- | --- | --- |
| `UsuarioServiceUnitTest` | Cadastro disponível, e-mail/CPF duplicado, manutenção do próprio e-mail, conflito com outra conta, ID inexistente, falha de integridade concorrente, bloqueio administrativo ausente e limites de senha | Repositório e encoder simulados isolam persistência e hash; a troca de senha também usa BCrypt real e confere `matches`. |
| `AuthFronteirasUnitTest` | Cadastro/login nulos ou inválidos, CPF duplicado e impedimento de autenticação/emissão de token para entradas inválidas | Repositório, encoder, AuthenticationManager e JwtService são fronteiras; os testes de integração mantêm segurança real. |
| `JwtPropertiesUnitTest` | Chave de 31/32 bytes, chave UTF-8, expiração ausente/zero/negativa e emissor ausente/vazio | Objetos reais, sem mocks. |
| `AdminBootstrapTddTest` | Senha mínima, limite de bytes, nome/e-mail/CPF inválidos, valores ausentes, disponibilidade da API e hash verificável nas fronteiras aceitas | Somente o repositório é simulado; Bean Validation e BCrypt são reais. |
| `MapeamentoUnitTest` | Identidade preservada no update, estado, campos opcionais, valor derivado protegido e paginação preservada | Entidades e DTOs reais, sem mocks. |
| `ContratosCotacaoUnitTest` | Respostas vazias, ativo/moeda divergentes, preços ausentes/inválidos e classificação segura de erros de plano, limite e autenticação | MockRestServiceServer controla a fronteira HTTP; nenhuma chave real ou cota de provedor é utilizada. |

Os testes existentes continuam protegendo o preço médio ponderado, venda parcial/total, saldo por corretora, isolamento de contas, rejeições 401/403 e as alterações concorrentes do último administrador. Asserções usam resultados conhecidos, sem reproduzir os algoritmos de produção.

Os casos novos seguem Arrange → Act → Assert. Os unitários são independentes, sem ordem de execução ou rede externa, usam entradas determinísticas e se aprovam/reprovam automaticamente. Essas escolhas aplicam FIRST; testes de integração têm custo maior e ficam concentrados nas fronteiras reais.

## Três ciclos TDD executados

As regras de `UsuarioService` já existiam e receberam testes de regressão. Não foram apresentadas como implementação retroativa por TDD. Os ciclos Red → Green ocorreram em três defeitos reais do administrador inicial:

1. **Senha com sete caracteres.** Antes da correção, a conta era consultada/criada mesmo com senha inferior ao mínimo. O teste falhou ao detectar acesso ao repositório. A validação passou a recusar a configuração antes de persistir. Evidências: [RED 1](evidencias-aula15/tdd1-red.txt) e [GREEN 1](evidencias-aula15/tdd1-green.txt).
2. **Senha acima de 72 bytes UTF-8.** Uma senha com 37 letras acentuadas possui 74 bytes. O BCrypt lançava exceção durante a inicialização. O teste reproduziu essa falha; a correção recusa a configuração sem interromper a API. Evidências: [RED 2](evidencias-aula15/tdd2-red.txt) e [GREEN 2](evidencias-aula15/tdd2-green.txt).
3. **E-mail inválido.** O bootstrap podia criar uma conta rejeitada pela validação do formulário de login. O teste comprovou a persistência indevida. A criação inicial passou a usar as mesmas restrições do DTO de cadastro administrativo. Evidências: [RED 3](evidencias-aula15/tdd3-red.txt) e [GREEN 3](evidencias-aula15/tdd3-green.txt).

Com os três testes verdes, a refatoração consolidou a normalização de textos em um método e reutilizou Bean Validation, evitando validações paralelas de nome, e-mail e CPF. A suíte completa aprovou essa versão refatorada. Nenhuma credencial existente é sobrescrita pelo bootstrap.

## Demonstração do portão

A medição inicial aprovou os testes, mas reprovou `verify` porque 67,85% de ramos fica abaixo de 80%: [evidência inicial](evidencias-aula15/baseline-portao.txt).

Na entrega de 15/11/2026, após os novos testes, uma exigência temporária de 100% voltou a reprovar pelo motivo esperado. A exigência então versionada de 80% aprovou os mesmos dados de cobertura: [100% rejeitado](evidencias-aula15/portao-100.txt) e [80% aprovado](evidencias-aula15/portao-80.txt). O piso atual foi elevado para 95% na ampliação de 17/11/2026.

Essa demonstração usa `jacoco:check@check-coverage` para reaplicar a configuração da execução Maven aos dados medidos, sem repetir a suíte nem mudar o `pom.xml`. A aprovação definitiva usa `clean verify` completo.

## Demonstração de mutação

A condição que protege o último administrador foi alterada temporariamente de `<= 1` para `< 1`, somente nos fontes locais usados pelos testes em H2. A aplicação Docker continuou com seu JAR independente.

`UltimoAdministradorIntegrationTest` detectou a regressão por falhas de asserção. A restauração do arquivo foi feita em `finally` e conferida pelo SHA-256 anterior/posterior. Os detalhes estão em [mutacao-resumo.json](evidencias-aula15/mutacao-resumo.json) e [mutacao-detectada.txt](evidencias-aula15/mutacao-detectada.txt).

O teste de alteração concorrente é relevante: bloquear apenas cada conta separadamente permite que dois administradores sejam rebaixados juntos. A suíte protege a regra de manter ao menos um ADMIN ativo. Na demonstração, 12 casos foram executados e nove falharam por asserção, sem erros de infraestrutura; o hash após a restauração coincidiu com o original.

## Executar e consultar

Na pasta `cansil`, em PowerShell:

```powershell
.\mvnw.cmd --batch-mode clean verify
Start-Process .\target\site\jacoco\index.html
.\scripts\resumir-cobertura.ps1
.\scripts\resumir-cobertura.ps1 -Lacunas
```

O comando `test` executa testes, mas o relatório e o portão estão associados a `verify`. O HTML mostra totais por pacote/classe, linhas não exercitadas e decisões parcialmente cobertas. Priorize caminhos de segurança, alterações de dados e cálculos financeiros ao interpretar as lacunas.

O OneDrive bloqueou a limpeza do `target` durante esta execução. O diretório padrão continua sendo `target`; uma propriedade permite contornar esse bloqueio:

```powershell
$taskBuildDir = Join-Path $env:TEMP 'fundo-cansil-aula15'
.\mvnw.cmd --batch-mode "-Dcansil.build.directory=$taskBuildDir" clean verify
.\scripts\resumir-cobertura.ps1 -Relatorio (Join-Path $taskBuildDir 'site/jacoco/jacoco.xml')
Start-Process (Join-Path $taskBuildDir 'site/jacoco/index.html')
```

No Docker, o build também executa `clean verify`. Para exportar as evidências, sem executar a aplicação:

```powershell
docker build --target verification-artifacts --output type=local,dest=dist/verificacao-docker .
Start-Process .\dist\verificacao-docker\jacoco\index.html
```

A imagem final contém o JAR de execução. O agente é usado na JVM de testes durante a compilação; os relatórios são exportados pela etapa específica de verificação.

## Verificação final — 15/11/2026

- O build Docker executou `clean verify` completo após restaurar a mutação, aprovando o piso de 80% de linhas e ramos: [registro](evidencias-aula15/docker-build.txt).
- A medição final do Docker foi **94,03% de linhas (977/1.039)** e **85,40% de ramos (462/541)**. Instruções: 94,60%; métodos: 91,31%. Os resultados identificam separadamente as execuções local e Docker: [resumo final](evidencias-aula15/final-docker-resumo.json) e [CSV final](evidencias-aula15/final-docker-jacoco.csv).
- Os relatórios finais de teste confirmam 336 casos, 335 aprovados, zero falhas/erros e um PostgreSQL opcional não executado: [totais](evidencias-aula15/final-docker-testes.json).
- O frontend aprovou seus 98 testes em nove arquivos: [registro Angular](evidencias-aula15/frontend.txt). Esses testes não são somados à cobertura Java.
- O HTML da evolução foi lido por HTTP: título, totais, CSS, página de classe e código-fonte responderam corretamente. O navegador integrado não conseguiu anexar uma visualização; não foi feita afirmação de inspeção visual por esse navegador. A leitura e os totais interpretados estão em [relatorio-html.json](evidencias-aula15/relatorio-html.json). A exportação final contém o HTML completo, disponível para abertura no navegador local.
- Backend, frontend e PostgreSQL ficaram saudáveis após a atualização. Login administrativo: 200; administração sem token: 401; tentativas reais de rebaixar ou desativar o último ADMIN: 409 com `ULTIMO_ADMINISTRADOR`.
- As contagens antes/depois permaneceram iguais: duas contas, um administrador ativo, seis operações e sete corretoras. Nenhuma conta ou operação de teste foi criada no banco real: [conferência da aplicação](evidencias-aula15/aplicacao.json).

## Ampliação da cobertura — 17/11/2026

Esta ampliação acrescentou **123 casos de teste** à entrega anterior, mantendo as regras de negócio e a análise de todas as 109 classes de produção. O critério do build ficou mais exigente: os mínimos versionados passaram de 80% para **95% de linhas e 95% de ramos**.

| Métrica | Entrega anterior | Medição local ampliada |
| --- | ---: | ---: |
| Linhas | 977 / 1.039 — 94,03% | 994 / 1.039 — 95,67% |
| Ramos | 462 / 541 — 85,40% | 522 / 541 — 96,49% |
| Instruções | 6.574 / 6.949 — 94,60% | 6.731 / 6.949 — 96,86% |

O ganho de ramos foi **11,09 pontos percentuais**. Os totais de linhas, instruções, ramos e classes permaneceram iguais; o ganho veio da execução de comportamentos adicionais, sem excluir código ou desativar testes.

### Cenários protegidos

- `CorretoraFronteirasUnitTest`: listagem de registros ativos/removidos, restauração de registro removido com identidade preservada, conflito de CNPJ durante regularização, exigências para novas compras, uso do saldo para vendas e exclusão limitada à conta proprietária.
- `BrasilApiCnpjContratosUnitTest` e `CnpjFronteirasUnitTest`: identidade divergente, razão social ausente/inválida, caracteres de controle, situações cadastrais, limites de tamanho, dígitos verificadores e respostas HTTP sem divulgação de conteúdo externo.
- `TransacaoFronteirasUnitTest`: entradas ausentes, quantidade e preço positivos com limites de precisão, horário do servidor, ativos novos em BRL/USD, venda que não utiliza saldo de outra corretora, posições zeradas e custo arredondado que não provoca divisão por zero.
- `ProdutoFronteirasUnitTest` e `StatusConverterUnitTest`: paginação limitada a 200 itens com ordenação preservada, filtros por grupo, identificadores ausentes/inexistentes, estado inválido e códigos persistidos conhecidos.
- `UsuarioIdentidadeUnitTest`: sessão ausente, identificação inválida no JWT, rejeição de combinação ID/e-mail de outra conta, manutenção do papel/estado persistidos e limpeza do contexto de segurança após cada caso.
- `CotacaoFallbackUnitTest`, `CotacaoMoedaUnitTest` e `CatalogoEAutenticacaoUnitTest`: cotações ausentes, negativas ou com identidade/fonte incorretas, recuperação pela próxima fonte, classificação segura de 403, preservação de BRL/USD e rejeição de moeda incompatível com o ativo.
- `CatalogoFronteirasUnitTest`: busca sem filtro, tamanho mínimo de página, índice muito alto sem overflow e retomada da consulta exatamente ao fim do intervalo de um minuto após falha do provedor.
- `CorsConfigTest`: origens sem host, com query ou fragmento são recusadas.

Repositórios e fronteiras HTTP são simulados nos unitários; entidades, cálculos e normalização permanecem reais. Nenhuma chave real ou cota externa é consumida. Os cenários acrescentados são testes de regressão de comportamentos já implementados, sem atribuir retroativamente ciclos TDD a essas regras.

### Evidências e reprodução

A suíte completa local encontrou **459 casos: 458 aprovados, zero falhas/erros e um teste opcional de migração PostgreSQL não executado**, pois depende de uma instância externa descartável configurada especificamente para ele.

- [Cobertura anterior](evidencias-aula15/ampliacao-2026-11-17/antes-resumo.json) e [CSV anterior](evidencias-aula15/ampliacao-2026-11-17/antes-jacoco.csv).
- [Cobertura local ampliada](evidencias-aula15/ampliacao-2026-11-17/final-local-resumo.json) e [CSV local](evidencias-aula15/ampliacao-2026-11-17/final-local-jacoco.csv).
- Portão de qualidade: [100% temporariamente exigidos e rejeitados](evidencias-aula15/ampliacao-2026-11-17/portao-100.txt), seguido de [95% versionados e aprovados](evidencias-aula15/ampliacao-2026-11-17/portao-95.txt), sem alterar o `pom.xml` durante essa demonstração.

O comando completo continua sendo `.\mvnw.cmd --batch-mode clean verify`. O Docker executa o mesmo ciclo e o relatório exportado continua disponível em `dist/verificacao-docker/jacoco/index.html`. As métricas desta seção pertencem ao backend Java.

### Resultado final no Docker e na aplicação

O build Linux de 17/11/2026 confirmou os mesmos resultados: **95,67% de linhas (994/1.039)** e **96,49% de ramos (522/541)**, com os pisos de 95% aprovados. Os 459 casos incluem **458 aprovados**, zero falhas/erros e o único teste PostgreSQL opcional não executado.

- [Resumo final JaCoCo](evidencias-aula15/ampliacao-2026-11-17/final-docker-resumo.json), [CSV completo](evidencias-aula15/ampliacao-2026-11-17/final-docker-jacoco.csv) e [resultados dos testes](evidencias-aula15/ampliacao-2026-11-17/final-docker-testes.json).
- [Build Docker com piso de 95%](evidencias-aula15/ampliacao-2026-11-17/docker-build.txt), [conferência dos contadores HTML](evidencias-aula15/ampliacao-2026-11-17/relatorio-html.json) e [ramos das classes críticas](evidencias-aula15/ampliacao-2026-11-17/classes-criticas.json).
- `TransacaoService`, `UsuarioService`, `BrasilApiCnpjClient`, `ProdutoService` e `CotacaoOrchestrator` tiveram 100% dos seus ramos exercitados nesta execução. Isso é uma medição de execução dos cenários testados, não uma prova de ausência de defeitos.
- O backend foi reconstruído e atualizado; os três serviços ficaram saudáveis. Login e administração: 200; requisição administrativa sem autenticação: 401.
- O PostgreSQL preservou as contagens anteriores: duas contas, um administrador ativo, seis operações e sete corretoras. A conferência não gravou operações nem alterou contas: [verificação da aplicação](evidencias-aula15/ampliacao-2026-11-17/aplicacao.json).

## Revisão do roteiro Postman — 17/11/2026

A conferência HTTP posterior encontrou três defeitos no módulo legado: validações padrão ignoradas ao selecionar somente os grupos Create/Update, descrição vazia de grupo causando 500 e resposta de atualização de produto emitida antes do recálculo de estoque. Foram corrigidos e protegidos por **nove novos testes de regressão**, incluindo a preservação da data original de cadastro e dos valores anteriores quando a atualização é inválida.

A suíte passou a **468 casos: 467 aprovados, zero falhas/erros e um teste PostgreSQL opcional não executado**. Builds local e Docker aprovaram os pisos de 95%, com **95,78% de linhas (998/1.042)** e **96,49% de ramos (522/541)**. O roteiro verificou 79 cenários via HTTP no banco H2 isolado; os scripts da coleção também aprovaram 158 asserções em adaptador Node. O aplicativo Postman e os provedores externos reais permanecem como conferência do usuário. [Roteiro, limites e evidências](../postman/README.md).

## Referências

- [JaCoCo Maven Plugin](https://www.jacoco.org/jacoco/trunk/doc/maven.html)
- [JaCoCo Check Goal](https://www.jacoco.org/jacoco/trunk/doc/check-mojo.html)
- [JUnit 5](https://junit.org/junit5/docs/current/user-guide/)
- [Spring MockMvc](https://docs.spring.io/spring-framework/reference/testing/mockmvc.html)
