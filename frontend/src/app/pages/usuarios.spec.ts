import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter, UrlTree } from '@angular/router';
import { vi } from 'vitest';
import { UsuariosPage } from './usuarios';
import { App } from '../app';
import { administrador } from '../core/auth.guard';
import { Sessao } from '../core/sessao';
import { UsuarioAdministrado } from '../core/modelos';

describe('Administração de usuários', () => {
  let http: HttpTestingController;
  const base = 'http://localhost:8080/api/usuarios';
  const admin: UsuarioAdministrado = { id: 7, nome: 'Admin Teste', email: 'admin@teste.invalid', papel: 'ADMIN', ativo: true };
  const user: UsuarioAdministrado = { id: 8, nome: 'Operador', email: 'user@teste.invalid', papel: 'USER', ativo: true };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    http = TestBed.inject(HttpTestingController);
    const sessao = TestBed.inject(Sessao);
    sessao.definirToken('token-admin-falso'); sessao.identificar(admin);
  });
  afterEach(() => http.verify());

  function abrir(lista: UsuarioAdministrado[] = [admin, user]) {
    const fixture = TestBed.createComponent(UsuariosPage);
    fixture.detectChanges();
    http.expectOne(base).flush(lista);
    fixture.detectChanges();
    return fixture;
  }


  function controles(fixture: ReturnType<typeof abrir>) {
    const tela: HTMLElement = fixture.nativeElement;
    return {
      tela,
      clicar(seletor: string) {
        tela.querySelector<HTMLButtonElement>(seletor)!.click();
        fixture.detectChanges();
      },
      preencher(seletor: string, valor: string) {
        const campo = tela.querySelector<HTMLInputElement | HTMLSelectElement>(seletor)!;
        campo.value = valor;
        campo.dispatchEvent(new Event(campo.tagName === 'SELECT' ? 'change' : 'input'));
        fixture.detectChanges();
      },
    };
  }

  it('combina busca, perfil e situação da conta na tabela', () => {
    const { tela, clicar, preencher } = controles(abrir([admin, { ...user, ativo: false }]));
    preencher('#usuarios-papel', 'USER');
    preencher('#usuarios-situacao', 'inativo');
    expect(tela.querySelectorAll('tbody tr')).toHaveLength(1);
    expect(tela.querySelector('.user-status')?.textContent).toContain('Inativa');
    preencher('#usuarios-busca', 'inexistente');
    expect(tela.textContent).toContain('Nenhum usuário encontrado');
    clicar('.users-list header button');
    expect(tela.textContent).toContain('Carregando usuários');
    http.expectOne(base).flush([]);
  });

  it('mostra campos obrigatórios e inclui a conta cadastrada na lista', () => {
    const fixture = abrir();
    const { tela, clicar, preencher } = controles(fixture);
    clicar('.workspace-heading button');
    clicar('form button[type=submit]');
    expect(tela.querySelector('.user-editor')?.textContent).toContain('Informe os 11 dígitos do CPF');
    preencher('#usuario-nome', 'Nova Pessoa');
    preencher('#usuario-email', 'nova@teste.invalid');
    preencher('#usuario-cpf', '12345678901');
    preencher('#usuario-senha', 'senha-teste-123');
    preencher('#usuario-confirmacao', 'senha-teste-123');
    clicar('form button[type=submit]');
    expect(tela.querySelector('form button')?.textContent).toContain('Cadastrando');
    const pedido = http.expectOne(base);
    expect(pedido.request.body.papel).toBe('USER');
    pedido.flush({ ...user, id: 9, nome: 'Nova Pessoa', email: 'nova@teste.invalid' });
    fixture.detectChanges();
    expect(tela.querySelector('tbody')?.textContent).toContain('Nova Pessoa');
    expect(tela.querySelector('.notice.success')?.textContent).toContain('Usuário cadastrado');
  });

  it('permite revisar uma mudança de perfil antes de confirmar pelo formulário', () => {
    const fixture = abrir();
    const { tela, clicar, preencher } = controles(fixture);
    clicar('button[aria-label="Editar Operador"]');
    preencher('#usuario-editar-papel', 'ADMIN');
    clicar('form button[type=submit]');
    expect(tela.querySelector('.user-confirmation')?.textContent).toContain('Administrador');
    clicar('.user-confirmation .button-quiet');
    expect(tela.querySelector('.user-confirmation')).toBeNull();
    http.expectNone(base + '/' + user.id);
    clicar('form button[type=submit]');
    clicar('.user-confirmation .button-primary');
    const pedido = http.expectOne(base + '/' + user.id);
    expect(pedido.request.body.papel).toBe('ADMIN');
    pedido.flush({ ...user, papel: 'ADMIN' });
    fixture.detectChanges();
    expect(tela.querySelectorAll('.user-profile-admin')).toHaveLength(2);
  });

  it('valida a redefinição e permite fechar os formulários sem enviar', () => {
    const { tela, clicar } = controles(abrir());
    clicar('button[aria-label="Redefinir senha de Operador"]');
    clicar('form button[type=submit]');
    expect(tela.querySelector('.user-editor')?.textContent).toContain('As senhas devem ser iguais');
    clicar('.user-cancel');
    expect(tela.querySelector('.user-editor')).toBeNull();
    clicar('.workspace-heading button');
    clicar('.user-close');
    expect(tela.querySelector('.user-editor')).toBeNull();
  });

  it('bloqueia a rota para visitante e usuário comum, permitindo apenas ADMIN', () => {
    const executar = () => TestBed.runInInjectionContext(() => administrador({} as never, {} as never));
    expect(executar()).toBe(true);
    TestBed.inject(Sessao).identificar(user);
    expect((executar() as UrlTree).toString()).toBe('/carteira');
    TestBed.inject(Sessao).limpar();
    expect((executar() as UrlTree).toString()).toBe('/login');
  });

  it('menu e identificação administrativos seguem o papel recebido da API', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('a[href="/usuarios"]')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('.user-role')?.textContent).toBe('Administrador');
    TestBed.inject(Sessao).identificar(user);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('a[href="/usuarios"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('.user-role')).toBeNull();
  });

  it('lista, busca e filtra sem mostrar senhas ou CPF', () => {
    const fixture = abrir(), page = fixture.componentInstance;
    expect(page.totalAtivos()).toBe(2); expect(page.totalAdmins()).toBe(1);
    page.busca.set('USER@TESTE'); expect(page.filtrados()).toEqual([user]);
    page.busca.set(''); page.filtroPapel.set('ADMIN'); expect(page.filtrados()).toEqual([admin]);
    expect(fixture.nativeElement.querySelectorAll('tbody tr')).toHaveLength(2);
    expect(fixture.nativeElement.querySelector('th')?.textContent).not.toContain('CPF');
  });

  it('cadastra com bearer, sem enviar confirmação, e bloqueia duplo envio', () => {
    const page = abrir().componentInstance;
    page.novo(); page.novoForm.setValue({ nome: ' Novo ', email: ' NOVO@TESTE.INVALID ', cpf: '123.123.123-12', senha: 'senha-teste-123', confirmacao: 'senha-teste-123', papel: 'ADMIN' });
    page.salvarNovo(); page.salvarNovo();
    const req = http.expectOne(base);
    expect(req.request.method).toBe('POST');
    expect(req.request.headers.get('Authorization')).toBe('Bearer token-admin-falso');
    expect(req.request.body).toEqual({ nome: 'Novo', email: 'novo@teste.invalid', cpf: '12312312312', senha: 'senha-teste-123', papel: 'ADMIN' });
    req.flush({ id: 9, nome: 'Novo', email: 'novo@teste.invalid', papel: 'ADMIN', ativo: true }, { status: 201, statusText: 'Created' });
    expect(page.usuarios()).toHaveLength(3); expect(page.novoForm.controls.senha.value).toBe('');
    expect(page.enviando()).toBe(false); expect(page.modo()).toBeNull();
  });

  it('rejeita confirmação divergente e senha acima do limite UTF-8', () => {
    const page = abrir().componentInstance;
    page.redefinirSenha(user);
    page.senhaForm.setValue({ senha: 'senha-teste-123', confirmacao: 'diferente' });
    page.salvarSenha(); http.expectNone(base + '/' + user.id + '/senha');
    page.senhaForm.setValue({ senha: 'é'.repeat(37), confirmacao: 'é'.repeat(37) });
    page.salvarSenha(); http.expectNone(base + '/' + user.id + '/senha');
  });

  it('edição cadastral não envia CPF ou senha', () => {
    const page = abrir().componentInstance;
    page.editar(user); page.edicaoForm.controls.nome.setValue('Nome atualizado');
    page.salvarEdicao();
    const req = http.expectOne(base + '/' + user.id);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ nome: 'Nome atualizado', email: user.email, papel: 'USER', ativo: true });
    req.flush({ ...user, nome: 'Nome atualizado' });
    expect(page.sucesso()).toBe('Cadastro atualizado.');
  });

  it('exige confirmação antes de alterar perfil ou desativar uma conta', () => {
    const page = abrir().componentInstance;
    page.editar(user); page.edicaoForm.patchValue({ papel: 'ADMIN', ativo: false });
    page.salvarEdicao();
    http.expectNone(base + '/' + user.id); expect(page.confirmacao()?.ativo).toBe(false);
    page.confirmarEdicao();
    const req = http.expectOne(base + '/' + user.id);
    expect(req.request.body.papel).toBe('ADMIN'); expect(req.request.body.ativo).toBe(false);
    req.flush({ ...user, papel: 'ADMIN', ativo: false });
    expect(page.totalAtivos()).toBe(1);
  });

  it('redefinição envia somente a nova senha e aceita 204', () => {
    const page = abrir().componentInstance;
    page.redefinirSenha(user); page.senhaForm.setValue({ senha: 'nova-senha-123', confirmacao: 'nova-senha-123' });
    page.salvarSenha();
    const req = http.expectOne(base + '/' + user.id + '/senha');
    expect(req.request.method).toBe('PUT'); expect(req.request.body).toEqual({ senha: 'nova-senha-123' });
    req.flush(null, { status: 204, statusText: 'No Content' });
    expect(page.senhaForm.controls.senha.value).toBe(''); expect(page.sucesso()).toBe('Senha redefinida.');
  });

  it('não repete alteração incerta e exige atualização antes de reenviar', () => {
    const page = abrir().componentInstance;
    page.editar(user); page.edicaoForm.controls.nome.setValue('Nome');
    page.salvarEdicao(); http.expectOne(base + '/' + user.id).error(new ProgressEvent('error'));
    expect(page.incerto()).toBe(true);
    page.salvarEdicao(); http.expectNone(base + '/' + user.id);
    page.carregar(); http.expectOne(base).flush([admin, { ...user, nome: 'Nome' }]);
    expect(page.incerto()).toBe(false); expect(page.modo()).toBeNull();
  });

  it('403 limpa dados administrativos e mantém a sessão para operações próprias', () => {
    const fixture = TestBed.createComponent(UsuariosPage);
    fixture.detectChanges();
    http.expectOne(base).flush({}, { status: 403, statusText: 'Forbidden' });
    expect(fixture.componentInstance.acessoNegado()).toBe(true);
    expect(fixture.componentInstance.usuarios()).toEqual([]);
    expect(TestBed.inject(Sessao).usuario()).toEqual(admin);
  });

  it('401 encaminha ao login e preserva o bloqueio de navegação durante envio', () => {
    const page = abrir().componentInstance;
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    page.editar(user); page.salvarEdicao();
    expect(page.enviando()).toBe(true);
    http.expectOne(base + '/' + user.id).flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(page.enviando()).toBe(false); expect(TestBed.inject(Sessao).usuario()).toBeNull();
    expect(navegar).toHaveBeenCalledWith(['/login']);
  });

  it('alterar o próprio papel encerra a sessão após concluir o envio', () => {
    const page = abrir([admin, { ...user, papel: 'ADMIN' }]).componentInstance;
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    page.editar(admin); page.edicaoForm.controls.papel.setValue('USER');
    page.salvarEdicao(); page.confirmarEdicao();
    http.expectOne(base + '/' + admin.id).flush({ ...admin, papel: 'USER' });
    expect(TestBed.inject(Sessao).usuario()).toBeNull(); expect(page.enviando()).toBe(false);
    expect(navegar).toHaveBeenCalledWith(['/login']);
  });

  it('bloqueia perfil e situação do último administrador, mantendo o cadastro editável', () => {
    const fixture = abrir(), page = fixture.componentInstance;
    page.editar(admin); fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('#usuario-editar-papel').disabled).toBe(true);
    expect(fixture.nativeElement.querySelector('#usuario-ativo').disabled).toBe(true);
    expect(fixture.nativeElement.querySelector('#usuario-editar-nome').disabled).toBe(false);
    expect(fixture.nativeElement.textContent).toContain('último administrador ativo');
    page.edicaoForm.controls.nome.setValue('Nome do administrador');
    page.salvarEdicao();
    const req = http.expectOne(base + '/' + admin.id);
    expect(req.request.body).toEqual({ nome: 'Nome do administrador', email: admin.email, papel: 'ADMIN', ativo: true });
    req.flush({ ...admin, nome: 'Nome do administrador' });
    expect(TestBed.inject(Sessao).usuario()?.nome).toBe('Nome do administrador');
  });

  it('administrador inativo não libera a remoção do último acesso administrativo', () => {
    const page = abrir([admin, { ...user, papel: 'ADMIN', ativo: false }]).componentInstance;
    page.editar(admin); page.edicaoForm.patchValue({ papel: 'USER', ativo: false });
    page.salvarEdicao(); page.confirmarEdicao();
    http.expectNone(base + '/' + admin.id);
    expect(page.erro()).toContain('pelo menos um administrador ativo');
    expect(page.confirmacao()).toBeNull();
    expect(page.edicaoForm.getRawValue()).toMatchObject({ papel: 'ADMIN', ativo: true });
  });

  it('libera os campos de contas comuns e bloqueia novamente após erro de edição do último admin', () => {
    const page = abrir().componentInstance;
    page.editar(admin); page.edicaoForm.controls.nome.setValue('Outro nome'); page.salvarEdicao();
    http.expectOne(base + '/' + admin.id).flush({}, { status: 400, statusText: 'Bad Request' });
    expect(page.edicaoForm.controls.papel.disabled).toBe(true);
    expect(page.edicaoForm.controls.ativo.disabled).toBe(true);
    expect(page.edicaoForm.controls.nome.enabled).toBe(true);
    page.editar(user);
    expect(page.edicaoForm.controls.papel.enabled).toBe(true);
    expect(page.edicaoForm.controls.ativo.enabled).toBe(true);
  });

  it('rejeição da API com lista desatualizada informa a regra e atualiza sem reenviar', () => {
    const page = abrir([admin, { ...user, papel: 'ADMIN' }]).componentInstance;
    page.editar(admin); page.edicaoForm.controls.ativo.setValue(false);
    page.salvarEdicao(); page.confirmarEdicao();
    http.expectOne(base + '/' + admin.id).flush({ code: 'ULTIMO_ADMINISTRADOR', message: 'mensagem arbitrária' },
      { status: 409, statusText: 'Conflict' });
    expect(page.erro()).toContain('pelo menos um administrador ativo');
    expect(page.erro()).not.toContain('mensagem arbitrária');
    expect(page.incerto()).toBe(false);
    http.expectOne(base).flush([admin, user]);
    expect(page.totalAdmins()).toBe(1); expect(page.modo()).toBeNull();
    expect(page.erro()).toContain('pelo menos um administrador ativo');
    http.expectNone(base + '/' + admin.id);
    expect(TestBed.inject(Sessao).usuario()).toEqual(admin);
  });
});
