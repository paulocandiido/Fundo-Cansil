# Aula 13 — Login e proteção da API com JWT

## O que foi implementado no Fundo Cansil

O backend usa Spring Security como **OAuth2 Resource Server** e tokens JWT assinados com HMAC SHA-256. A API é stateless: não cria sessão HTTP e cada requisição protegida precisa enviar `Authorization: Bearer <token>`.

- `POST /api/auth/cadastro` e `POST /api/auth/login` são públicos.
- `GET /api/auth/me` devolve a identidade autenticada, inclusive o papel.
- As demais rotas exigem um JWT válido.
- Exclusões de produtos e grupos exigem `ADMIN`.
- A exclusão de corretora continua disponível ao dono autenticado do cadastro.
- Senhas são armazenadas exclusivamente como hash BCrypt.
- Usuários possuem `papel` (`USER` ou `ADMIN`) e estado `ativo` persistidos no banco.
- Falhas de autenticação e autorização retornam JSON padronizado com HTTP 401 ou 403.

O endpoint legado `GET /api/usuarios/me` foi mantido para compatibilidade, mas novas integrações devem usar `/api/auth/me`.

## Conteúdo do token

O token contém apenas dados de autenticação necessários:

| Claim | Conteúdo |
| --- | --- |
| `iss` | Emissor configurado em `JWT_ISSUER` |
| `sub` | E-mail normalizado do usuário |
| `uid` | ID imutável da conta; acrescentado na Aula 14 para proteger a troca/reutilização de e-mail |
| `iat` | Momento de emissão |
| `exp` | Momento de expiração |
| `authorities` | `ROLE_USER` ou `ROLE_ADMIN` |

Senha, CPF e chaves de provedores nunca entram no token. JWT é assinado, mas seu conteúdo não é criptografado; portanto, não coloque informações confidenciais nas claims.

## Configuração

No perfil `dev`, configure por variáveis de ambiente:

```dotenv
JWT_SECRET=use-um-segredo-aleatorio-com-pelo-menos-32-bytes
JWT_EXPIRATION=60m
JWT_ISSUER=fundo-cansil
```

O segredo não possui valor padrão e não deve ser versionado. Alterar `JWT_SECRET` ou `JWT_ISSUER` invalida tokens já emitidos.

Um administrador inicial pode ser criado uma única vez no perfil `dev`:

```dotenv
APP_ADMIN_NAME=Administrador
APP_ADMIN_EMAIL=admin@exemplo.local
APP_ADMIN_CPF=00000000000
APP_ADMIN_PASSWORD=troque-por-uma-senha-forte
```

Se `APP_ADMIN_PASSWORD` estiver vazia, nada é criado. Se o e-mail já existir, o inicializador não altera a conta nem a senha. O CPF precisa ter 11 dígitos e estar livre: se já pertencer a outra conta, o cadastro é ignorado com aviso e a API continua disponível. O inicializador nunca promove contas existentes automaticamente. Depois da primeira inicialização, remova a senha do ambiente e recrie o backend.

## Fluxo de uso

1. Cadastre uma conta em `/api/auth/cadastro`; ela nasce como `USER` e ativa.
2. Faça login em `/api/auth/login`.
3. Guarde o token somente em memória no frontend.
4. Envie o cabeçalho Bearer em cada chamada protegida.
5. Em 401, descarte o token e peça novo login. Em 403, mantenha a sessão e informe que o usuário não tem permissão.

Não há refresh token, revogação individual, recuperação de senha ou gerenciamento administrativo de contas nesta etapa.

## Migração e compatibilidade

A migração Liquibase `007-seguranca-jwt.xml` adiciona `papel` e `ativo` à tabela `usuario`. Contas existentes recebem `USER` e permanecem ativas. As senhas existentes continuam válidas quando já estavam armazenadas com BCrypt.

## Verificação

Os testes automatizados cobrem cadastro e hash BCrypt, login correto e incorreto, claims do JWT, assinatura adulterada, expiração, usuário inativo, acesso sem token, diferença entre 401 e 403, papéis `USER`/`ADMIN` e ausência de dados sensíveis nas respostas.

Exemplos copiáveis ficam em `docs/frontend/requisicoes.http`. Para executar toda a suíte no PowerShell:

```powershell
.\mvnw.cmd clean test
```
