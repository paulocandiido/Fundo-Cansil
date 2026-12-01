# Roteiro Postman — Fundo Cansil

Verificação de 17/11/2026. Importe `Fundo-Cansil.postman_collection.json` no Postman.

## Executar

1. Na coleção, abra **Variables** e preencha `baseUrl` (padrão `http://127.0.0.1:8080`), `adminEmail` e `adminSenha` com uma conta ADMIN existente. Não compartilhe os valores privados.
2. Execute o caso **01** e continue na ordem. Ele gera e-mails/CPFs fictícios únicos; os logins e cadastros seguintes salvam tokens e IDs automaticamente.
3. Em cada resposta, confira o status e os testes da aba **Test Results**. Rejeições esperadas, como 401 e 403, são sucesso quando coincidem com o cenário.
4. A coleção tem **79 cenários**, sendo **71 habilitados por padrão**. Os demais são opcionais e descritos abaixo. A planilha acompanha os mesmos IDs, bodies e exemplos de resposta, além dos campos para registrar sua execução.
5. Continue até a limpeza e desativação das contas de teste. São removidos somente produtos, grupos e corretoras dos IDs retornados nesta execução. As quatro contas criadas ficam desativadas: a API não oferece DELETE de usuários. Se a execução for interrompida, pode haver dados de teste pendentes de limpeza.

O acesso de USER/ADMIN é definido em cada requisição. Requests com corpo usam **Body → raw → JSON** e `Content-Type: application/json`. Não é necessário copiar manualmente os Bearer tokens quando se usa a coleção.

## Opcionais

- `executarUSA=true`: casos 69–71. Requer que o provedor configurado forneça o ativo AAPL; a moeda esperada da operação é USD.
- `executarDiagnosticos=true`: caso 72 pressupõe um provedor controlado que responda com falha e produz 503. O caso 73 requer `token_expirado`, emitido pela sua API e já expirado. Token adulterado ou aleatório não comprova expiração.
- `executarUltimoAdmin=true`: casos 74–76. O script conta os administradores ativos e pula as tentativas de desativação/rebaixamento se não houver exatamente um. A resposta esperada é 409, código `ULTIMO_ADMINISTRADOR`.

Todas essas opções iniciam `false`. As consultas de CNPJ, catálogo e cotação dependem da disponibilidade real e das cotas dos provedores. As chaves ficam no backend; não precisam ser informadas na coleção.

## Conferência realizada

Foram executadas **79 requisições HTTP reais** contra o JAR corrigido, em JVM separada na porta 18180, com H2 em memória e respostas externas controladas via HTTP. Foram conferidos status e conteúdo; resultado: **79 aprovadas, zero falhas**. O aplicativo Postman não foi executado nessa conferência. A execução pelo usuário e a disponibilidade real dos provedores são verificações adicionais.

As respostas capturadas em [`verificacao-2026-11-17/resultados.json`](verificacao-2026-11-17/resultados.json) contêm dados fictícios. Tokens foram omitidos. IDs, horários e cotações de exemplo não precisam coincidir com os recebidos no ambiente local.

Os scripts exportados também foram executados em um adaptador `pm` em sandbox Node, com novas chamadas ao mesmo ambiente isolado: **79 pedidos e 158 asserções aprovados**, além de conferir que os oito opcionais são pulados por padrão. Esse teste complementa a conferência HTTP e não substitui a execução no aplicativo Postman: [`colecao-scripts.json`](verificacao-2026-11-17/colecao-scripts.json).

### Defeitos encontrados e corrigidos

1. PUT de produto devolvia estoque zero antes do recálculo de persistência. Agora atualiza a entidade existente, preserva a data original e executa o recálculo antes de montar a resposta.
2. Restrições padrão de validação eram ignoradas ao validar somente os grupos Create/Update. Preço e saldo negativos passam a retornar 400.
3. Descrição vazia de grupo chegava à persistência e retornava 500. Agora é recusada na entrada com 400; a validação também cobre os textos obrigatórios do produto.

O primeiro roteiro teve 75 aprovações e quatro falhas: três causas e uma consequência na limpeza do grupo. As evidências anteriores foram preservadas em `resultados-antes-da-correcao.json`.

Foram acrescentados **nove testes de regressão** em `PostmanContratoIntegrationTest`. A suíte completa passou com **468 casos: 467 aprovados, zero falhas/erros e um teste opcional de migração PostgreSQL não executado**. JaCoCo local: **95,78% de linhas (998/1.042)** e **96,49% de ramos (522/541)**, mantendo os mínimos de 95%.

O build Docker confirmou os mesmos totais e a mesma cobertura: [testes](verificacao-2026-11-17/testes-docker.json), [cobertura](verificacao-2026-11-17/cobertura-docker.json) e [build](verificacao-2026-11-17/docker-build.txt). Backend, frontend e PostgreSQL ficaram saudáveis. Login/administração retornaram 200; acessos sem token na API direta e pelo proxy retornaram 401. As contagens do banco real permaneceram duas contas, um ADMIN ativo, seis operações e sete corretoras: [conferência da aplicação](verificacao-2026-11-17/aplicacao.json).

## Referências

- [Formato de coleção Postman v2.1](https://schema.postman.com/json/collection/v2.1.0/docs/index.html)
- [Scripts e salto de requisições opcionais](https://learning.postman.com/docs/tests-and-scripts/write-scripts/postman-sandbox-reference/pm-execution)
