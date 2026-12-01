import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { CadastroPage } from './cadastro';
import { LoginPage } from './login';

describe('Formulários de acesso', () => {
  let http: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('sinaliza credenciais obrigatórias e permite corrigir o login após rejeição', () => {
    const fixture = TestBed.createComponent(LoginPage);
    fixture.detectChanges();
    const tela: HTMLElement = fixture.nativeElement;
    const enviar = tela.querySelector<HTMLButtonElement>('button[type=submit]')!;
    const senha = tela.querySelector<HTMLInputElement>('#senha')!;
    enviar.click();
    fixture.detectChanges();
    expect(tela.querySelector('#email-erro')?.textContent).toContain('e-mail válido');
    expect(senha.getAttribute('aria-invalid')).toBe('true');
    tela.querySelector<HTMLButtonElement>('.password-toggle')!.click();
    fixture.detectChanges();
    expect(senha.type).toBe('text');
    fixture.componentInstance.form.setValue({ email: 'user@teste.invalid', senha: 'teste1234' });
    enviar.click();
    fixture.detectChanges();
    expect(enviar.disabled).toBe(true);
    http.expectOne(req => req.url.endsWith('/api/auth/login')).flush({}, { status: 401, statusText: 'Unauthorized' });
    fixture.detectChanges();
    expect(tela.querySelector('[role=alert]')?.textContent?.trim()).toBeTruthy();
    expect(senha.value).toBe('');
    expect(enviar.disabled).toBe(false);
  });

  it('indica erros, alterna a visibilidade das senhas e encaminha ao login após o cadastro', () => {
    const fixture = TestBed.createComponent(CadastroPage);
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture.detectChanges();
    const tela: HTMLElement = fixture.nativeElement;
    const enviar = tela.querySelector<HTMLButtonElement>('button[type=submit]')!;
    enviar.click();
    fixture.detectChanges();
    expect(tela.querySelectorAll('input[aria-invalid=true]')).toHaveLength(5);
    for (const botao of tela.querySelectorAll<HTMLButtonElement>('.password-toggle')) botao.click();
    fixture.detectChanges();
    expect(tela.querySelector('#nova-senha')?.getAttribute('type')).toBe('text');
    expect(tela.querySelector('#confirmacao')?.getAttribute('type')).toBe('text');
    fixture.componentInstance.form.setValue({
      nome: 'Teste', cpf: '12345678901', email: 'user@teste.invalid', senha: 'senha1234', confirmacao: 'diferente',
    });
    enviar.click();
    fixture.detectChanges();
    expect(tela.querySelector('#confirmacao-erro')?.textContent).toContain('iguais');
    fixture.componentInstance.form.controls.confirmacao.setValue('senha1234');
    enviar.click();
    fixture.detectChanges();
    expect(enviar.textContent).toContain('Criando conta');
    const pedido = http.expectOne(req => req.url.endsWith('/api/auth/cadastro'));
    expect(pedido.request.body.confirmacao).toBeUndefined();
    pedido.flush({ id: 1, nome: 'Teste', email: 'user@teste.invalid' });
    expect(navegar).toHaveBeenCalledWith(['/login'], { queryParams: { cadastro: 'sucesso' } });
  });
});
