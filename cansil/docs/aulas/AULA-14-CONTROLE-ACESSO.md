# Aula 14 — Controle de acesso baseado em papéis no Fundo Cansil

## Política e adaptação ao domínio

O projeto usa os papéis existentes `USER` e `ADMIN`. O JWT identifica a conta e carrega suas authorities; a autorização decide quais operações ela pode executar.

A adaptação ao Fundo Cansil preserva duas funções aprovadas do produto: o cadastro público sempre cria `USER`, e usuários comuns continuam comprando, vendendo e gerenciando as corretoras da própria conta. A regra didática de escrita exclusiva do administrador se aplica aos cadastros gerais de produtos/grupos e à administração de usuários.

| Recurso ou operação | Público | USER | ADMIN |
| --- | :---: | :---: | :---: |
| Login | Sim | Sim | Sim |
| Autocadastro, sempre com papel USER | Sim | Sim | Sim |
| Consultar o próprio perfil | Não | Sim | Sim |
| Consultar produtos e grupos | Não | Sim | Sim |
| Criar, editar e excluir produtos/grupos | Não | Não | Sim |
| Listar, consultar, criar e editar usuários | Não | Não | Sim |
| Definir papel, ativar/desativar e redefinir senha | Não | Não | Sim |
| Carteira, corretoras e operações próprias | Não | Sim | Sim |
| Consultar ou movimentar carteira alheia | Não | Não | Não |

## Segurança em dois níveis

`SecurityFilterChain` exige autenticação em todas as rotas, exceto os POSTs de login e autocadastro e o console H2 do ambiente de testes. JWTs inválidos ou ausentes recebem 401.

`@EnableMethodSecurity` ativa a autorização por método:

- `ProdutoResource` e `GrupoProdutoResource`: `@PreAuthorize("hasRole('ADMIN')")` nos métodos POST, PUT e DELETE. A regra acompanha a operação mesmo quando o caminho muda.
- `UsuarioResource`: `@PreAuthorize("hasRole('ADMIN')")` na classe, cobrindo toda a API administrativa.
- `/api/usuarios/me`: exceção explícita `isAuthenticated()` para manter compatibilidade com o perfil próprio.
- `UsuarioService`: proteção de classe adicional para impedir chamadas administrativas por outras entradas sem o papel necessário.

O frontend possui guard de administrador e menu condicional. Essas medidas organizam a interface; o servidor sempre confere o papel e responde 403 com JSON padronizado quando falta permissão.

## API administrativa

| Método | URL | Resultado |
| --- | --- | --- |
| GET | `/api/usuarios` | 200, lista ordenada por nome/id |
| GET | `/api/usuarios/{id}` | 200, uma conta; 404 se inexistente |
| POST | `/api/usuarios` | 201 com Location e cadastro |
| PUT | `/api/usuarios/{id}` | 200 com cadastro atualizado |
| PUT | `/api/usuarios/{id}/senha` | 204, sem corpo |

O cadastro recebe `{nome,email,cpf,senha,papel}` e cria uma conta ativa. A edição recebe `{nome,email,papel,ativo}` e não troca CPF nem senha. A troca de senha recebe somente `{senha}`.

As respostas contêm `{id,nome,email,papel,ativo}`. Não há serialização direta da entidade, CPF nas respostas, senha ou hash. E-mail é normalizado; duplicidade de e-mail/CPF retorna 409. Senhas exigem pelo menos 8 caracteres e no máximo 72 bytes UTF-8 e passam pelo PasswordEncoder BCrypt antes da persistência.

Não há exclusão de usuários. A desativação preserva os registros e impede novos logins.

## Tela Usuários

Após entrar como ADMIN, abra **Usuários** na navegação:

1. Pesquise pelo nome, e-mail ou ID e filtre por perfil/situação.
2. Use **Novo usuário** para criar uma conta operacional ou administrativa.
3. Use **Editar** para alterar nome, e-mail, papel e situação.
4. Confirme alterações de papel e ativação/desativação.
5. Use **Redefinir senha** no formulário separado.

Os formulários impedem duplo envio e limpam os campos de senha após a operação. Falhas de rede não repetem escritas automaticamente: atualize e confira a lista antes de reenviar. Se houve redefinição de senha com resultado incerto, confirme o acesso com a nova credencial.

Ao alterar o próprio e-mail, papel, situação ou senha, a interface encerra a sessão e pede novo login. Alterar apenas o nome atualiza o cabeçalho.

`APP_ADMIN_*` continua sendo apenas o bootstrap: depois que a conta existe, utilize a tela administrativa para mudanças. Não é necessário editar o `.env` para cada alteração cadastral.

## Autorização horizontal

As consultas e movimentações financeiras usam a identidade autenticada para filtrar os registros. Por exemplo, uma corretora só pode ser removida quando pertence à conta conectada; informar o ID de uma corretora alheia não concede acesso. O papel ADMIN não substitui esse vínculo de propriedade.

Como o e-mail passou a ser editável, os tokens também incluem `uid`, o ID imutável do usuário. O backend valida esse identificador e confere o vínculo ID/e-mail nas operações próprias. Assim, reutilizar um endereço não permite que um token antigo assuma a identidade de outra conta. Tokens anteriores a essa atualização exigem novo login.

## Proteção do último administrador

O sistema deve manter pelo menos um administrador ativo. Rebaixar ou desativar o último ADMIN ativo retorna 409 com `code: "ULTIMO_ADMINISTRADOR"`, antes de gravar qualquer mudança. Um ADMIN inativo não conta como substituto. É possível transferir o acesso cadastrando ou ativando outro ADMIN primeiro.

As entidades já possuem papel e estado ativo desde a Aula 13. A migração `008-proteger-ultimo-administrador.xml` acrescenta somente uma linha de bloqueio administrativo, sem remover dados nem alterar credenciais. As edições adquirem esse bloqueio no banco antes da validação, serializando alterações concorrentes inclusive entre instâncias da aplicação.

Na tela de usuários, perfil e situação do último administrador ficam bloqueados com uma orientação. Nome, e-mail e senha continuam editáveis. Se outra sessão tornar a lista desatualizada, a rejeição da API mostra a regra e recarrega a lista, sem repetir a alteração.

## Limitações discutidas na aula

- Um JWT já emitido pode continuar válido até `exp`, mesmo depois de desativação, redefinição de senha ou mudança de papel. Revogação imediata não faz parte desta etapa.
- Auditoria completa de alterações, rate limiting e publicação com HTTPS são evoluções separadas.

## Verificação

`UsuarioResourceIntegrationTest` cobre BCrypt, DTOs seguros, consultas/criação/edição, troca de senha, desativação, duplicidades, validação, ausência de DELETE, acesso anônimo 401 e acesso USER 403. Também testa JWT real, chamada direta ao serviço e a preservação do acesso financeiro próprio.

Uma regressão adicional reproduz troca e reutilização de e-mail e garante que o token antigo receba 401, preservando a identidade da conta original.

Os testes Angular cobrem guard, menu por papel, listagem/filtros, contratos de criação/edição/senha, confirmação de mudanças de acesso, envio duplicado, limite UTF-8, falhas 401/403, resultado incerto e encerramento da própria sessão.

`UltimoAdministradorIntegrationTest` usa banco isolado e cobre rebaixamento, desativação, transferência de acesso, administrador inativo, edição cadastral/senha e requisição direta com JWT real. Duas alterações simultâneas sobre administradores diferentes resultam em uma alteração aceita e outra rejeitada, preservando um ADMIN ativo. Os testes Angular cobrem o bloqueio dos campos e o tratamento de lista desatualizada.

```powershell
.\mvnw.cmd test
# Na pasta irmã frontend:
npm.cmd test -- --watch=false
```

Os exemplos manuais estão em `docs/frontend/aula14.http`. Use credenciais e tokens reais somente em uma cópia privada.

### Registro de conclusão — 15/11/2026

- Suíte Angular: 93 testes aprovados em 9 arquivos.
- Backend: build Docker com `mvn verify` aprovado, incluindo a regressão de edição/reutilização de e-mail. Os relatórios da suíte somam 214 casos, zero falhas/erros e um teste opcional de migração PostgreSQL ignorado por não receber a configuração externa de teste.
- Build Angular `production,docker` aprovado: 446,21 kB iniciais, abaixo do limite de 500 kB.
- Login administrativo real e GET `/api/usuarios` confirmados pelo proxy do frontend: 200, com as duas contas existentes preservadas.
- Resposta administrativa conferida: somente `id,nome,email,papel,ativo`.
- API administrativa anônima: 401. A distinção USER/ADMIN e as escritas administrativas foram verificadas nos testes de integração com JWT real e autenticação simulada.
- Página Angular `/usuarios`: 200; preflight CORS para PUT: 200 com origem explícita e Authorization permitido.
- PostgreSQL, backend e frontend saudáveis. Nenhuma conta ou operação de teste foi criada no banco real nesta verificação.

O primeiro aguardo do Compose excedeu 180 segundos sob carga de compilação; o backend concluiu a inicialização sem reinícios. Após a compilação final, a atualização foi aguardada com limite de 300 segundos e os três serviços foram verificados saudáveis.

### Correção do último administrador — 15/11/2026

- Testes direcionados do backend: 24 aprovados, incluindo 12 casos da nova proteção e a regressão da administração de usuários.
- Suíte Angular atualizada: 98 testes aprovados em 9 arquivos.
- Build completo Docker aprovado com `mvn verify` e build Angular de produção; PostgreSQL, backend e frontend saudáveis.
- A conta administrativa existente havia sido rebaixada, deixando zero ADMINs ativos. Seu papel foi restaurado para ADMIN ativo, preservando senha e demais dados; as duas contas existentes foram mantidas.
- Login administrativo e listagem real: 200 pelo proxy do frontend.
- Tentativas reais de rebaixamento, desativação e ambas as mudanças juntas: 409 com `ULTIMO_ADMINISTRADOR`. Após as rejeições, o banco manteve um administrador ativo.
- Nenhuma conta ou operação de teste foi adicionada ao banco real. Para atualizar o papel na interface após a restauração, recarregue a página e faça novo login.
