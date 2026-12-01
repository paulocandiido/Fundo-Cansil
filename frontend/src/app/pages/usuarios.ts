import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize, Observable } from 'rxjs';
import { Api, ErroApi, MENSAGEM_ULTIMO_ADMINISTRADOR } from '../core/api';
import { Papel, UsuarioAdministrado, UsuarioEdicao } from '../core/modelos';
import { Sessao } from '../core/sessao';
import { OperacaoEmEnvio } from '../core/operacao-em-envio';
import { limiteSenhaUtf8, senhasIguais } from '../core/validadores';
import { UiIcon } from '../shared/ui';
import { iniciais } from '../shared/visual';

@Component({
  selector: 'app-usuarios',
  imports: [ReactiveFormsModule, RouterLink, UiIcon],
  templateUrl: './usuarios.html',
})
export class UsuariosPage implements OnInit {
  private readonly api = inject(Api);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly sessao = inject(Sessao);
  private readonly fb = inject(FormBuilder);
  private loginPendente = false;
  private atualizarAposConflito = false;
  readonly enviando = inject(OperacaoEmEnvio).ativa;
  readonly carregando = signal(false);
  readonly usuarios = signal<UsuarioAdministrado[]>([]);
  readonly iniciais = iniciais;
  readonly carregada = signal(false);
  readonly erro = signal('');
  readonly erroLista = signal('');
  readonly sucesso = signal('');
  readonly incerto = signal(false);
  readonly acessoNegado = signal(false);
  readonly modo = signal<'novo' | 'editar' | 'senha' | null>(null);
  readonly selecionado = signal<UsuarioAdministrado | null>(null);
  readonly confirmacao = signal<UsuarioEdicao | null>(null);
  readonly busca = signal('');
  readonly filtroPapel = signal('');
  readonly filtroSituacao = signal('');
  readonly totalAtivos = computed(() => this.usuarios().filter(u => u.ativo).length);
  readonly totalAdmins = computed(() => this.usuarios().filter(u => u.papel === 'ADMIN' && u.ativo).length);
  readonly ultimoAdministradorSelecionado = computed(() => {
    const usuario = this.selecionado();
    return usuario?.papel === 'ADMIN' && usuario.ativo && this.totalAdmins() <= 1;
  });
  readonly filtrados = computed(() => {
    const busca = this.busca().trim().toLocaleLowerCase('pt-BR');
    return this.usuarios().filter(u =>
      (!busca || (u.nome + ' ' + u.email + ' ' + u.id).toLocaleLowerCase('pt-BR').includes(busca))
      && (!this.filtroPapel() || u.papel === this.filtroPapel())
      && (!this.filtroSituacao() || u.ativo === (this.filtroSituacao() === 'ativo')));
  });
  readonly novoForm = this.fb.nonNullable.group({
    nome: ['', [Validators.required, Validators.maxLength(120)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(160)]],
    cpf: ['', [Validators.required, Validators.pattern(/^(?:[0-9]{11}|[0-9]{3}\.[0-9]{3}\.[0-9]{3}-[0-9]{2})$/)]],
    senha: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72), limiteSenhaUtf8]],
    confirmacao: ['', Validators.required],
    papel: this.fb.nonNullable.control<Papel>('USER', Validators.required),
  }, { validators: senhasIguais });
  readonly edicaoForm = this.fb.nonNullable.group({
    nome: ['', [Validators.required, Validators.maxLength(120)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(160)]],
    papel: this.fb.nonNullable.control<Papel>('USER', Validators.required),
    ativo: [true],
  });
  readonly senhaForm = this.fb.nonNullable.group({
    senha: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72), limiteSenhaUtf8]],
    confirmacao: ['', Validators.required],
  }, { validators: senhasIguais });

  ngOnInit() { this.carregar(); }

  carregar(preservarErro = false) {
    if (this.carregando() || this.enviando()) return;
    this.carregando.set(true); this.erroLista.set('');
    this.api.usuarios().pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.carregando.set(false))).subscribe({
      next: lista => {
        this.usuarios.set(lista); this.carregada.set(true); this.incerto.set(false);
        this.acessoNegado.set(false); if (!preservarErro) this.erro.set(''); this.limparEditor();
      },
      error: (e: ErroApi) => { this.erroLista.set(e.message); this.tratarAcesso(e); },
    });
  }

  novo() {
    if (this.bloqueado()) return;
    this.limparEditor(); this.erro.set(''); this.sucesso.set(''); this.modo.set('novo');
  }

  editar(usuario: UsuarioAdministrado) {
    if (this.bloqueado()) return;
    this.limparEditor(); this.erro.set(''); this.sucesso.set('');
    this.selecionado.set(usuario); this.modo.set('editar');
    this.edicaoForm.setValue({ nome: usuario.nome, email: usuario.email, papel: usuario.papel, ativo: usuario.ativo });
    this.aplicarProtecaoAdministrador();
  }

  redefinirSenha(usuario: UsuarioAdministrado) {
    if (this.bloqueado()) return;
    this.limparEditor(); this.erro.set(''); this.sucesso.set('');
    this.selecionado.set(usuario); this.modo.set('senha');
  }

  cancelar() { if (!this.enviando()) this.limparEditor(); }

  salvarNovo() {
    if (this.bloqueado()) return;
    for (const campo of ['nome', 'email', 'cpf'] as const) {
      this.novoForm.controls[campo].setValue(this.novoForm.controls[campo].value.trim());
    }
    this.novoForm.markAllAsTouched();
    if (this.bloqueado() || this.novoForm.invalid) return;
    const dados = this.novoForm.getRawValue();
    this.enviar(this.api.criarUsuario({
      nome: dados.nome.trim(), email: dados.email.trim().toLowerCase(),
      cpf: dados.cpf.replace(/\D/g, ''), senha: dados.senha, papel: dados.papel,
    }), usuario => { this.atualizarLista(usuario); this.limparEditor(); this.sucesso.set('Usuário cadastrado.'); });
  }

  salvarEdicao() {
    if (this.bloqueado() || this.confirmacao()) return;
    for (const campo of ['nome', 'email'] as const) {
      this.edicaoForm.controls[campo].setValue(this.edicaoForm.controls[campo].value.trim());
    }
    this.edicaoForm.markAllAsTouched();
    const usuario = this.selecionado();
    if (this.bloqueado() || this.edicaoForm.invalid || !usuario || this.confirmacao()) return;
    const dados = this.edicaoForm.getRawValue();
    dados.nome = dados.nome.trim(); dados.email = dados.email.trim().toLowerCase();
    if (!this.validarAdministrador(dados)) return;
    if (dados.papel !== usuario.papel || dados.ativo !== usuario.ativo) {
      this.confirmacao.set(dados); this.edicaoForm.disable(); return;
    }
    this.persistirEdicao(dados);
  }

  confirmarEdicao() {
    const dados = this.confirmacao();
    if (dados && !this.bloqueado()) this.persistirEdicao(dados);
  }

  cancelarConfirmacao() {
    if (this.enviando()) return;
    this.confirmacao.set(null); this.edicaoForm.enable();
    this.aplicarProtecaoAdministrador();
  }

  salvarSenha() {
    this.senhaForm.markAllAsTouched();
    const usuario = this.selecionado();
    if (this.bloqueado() || this.senhaForm.invalid || !usuario) return;
    this.enviar(this.api.alterarSenhaUsuario(usuario.id, this.senhaForm.getRawValue().senha), () => {
      this.limparEditor(); this.sucesso.set('Senha redefinida.');
      if (this.sessao.usuario()?.id === usuario.id) this.encerrarSessao();
    });
  }

  private persistirEdicao(dados: UsuarioEdicao) {
    const usuario = this.selecionado();
    if (!usuario || !this.validarAdministrador(dados)) return;
    this.confirmacao.set(null);
    this.enviar(this.api.atualizarUsuario(usuario.id, dados), atualizado => {
      this.atualizarLista(atualizado); this.limparEditor(); this.sucesso.set('Cadastro atualizado.');
      const atual = this.sessao.usuario();
      if (atual?.id === atualizado.id) {
        if (atual.email !== atualizado.email || atualizado.papel !== 'ADMIN' || !atualizado.ativo) this.encerrarSessao();
        else this.sessao.identificar(atualizado);
      }
    });
  }

  private enviar<T>(pedido: Observable<T>, concluir: (resposta: T) => void) {
    this.enviando.set(true); this.erro.set(''); this.sucesso.set('');
    this.novoForm.disable(); this.edicaoForm.disable(); this.senhaForm.disable();
    pedido.pipe(takeUntilDestroyed(this.destroyRef), finalize(() => {
      this.enviando.set(false); this.novoForm.enable(); this.edicaoForm.enable(); this.senhaForm.enable();
      this.aplicarProtecaoAdministrador();
      this.encaminharLogin();
      if (this.atualizarAposConflito && !this.destroyRef.destroyed) {
        this.atualizarAposConflito = false;
        this.carregar(true);
      }
    })).subscribe({
      next: concluir,
      error: (e: ErroApi) => {
        this.erro.set(e.message); this.incerto.set(e.resultadoIncerto);
        if (e.codigo === 'ULTIMO_ADMINISTRADOR') {
          this.carregada.set(false); this.atualizarAposConflito = true;
        }
        this.limparSenhas(); this.tratarAcesso(e);
      },
    });
  }

  private atualizarLista(usuario: UsuarioAdministrado) {
    this.usuarios.update(lista => [...lista.filter(u => u.id !== usuario.id), usuario]
      .sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR') || a.id - b.id));
  }

  private aplicarProtecaoAdministrador() {
    if (this.ultimoAdministradorSelecionado()) {
      this.edicaoForm.controls.papel.disable();
      this.edicaoForm.controls.ativo.disable();
    }
  }

  private validarAdministrador(dados: UsuarioEdicao) {
    if (this.ultimoAdministradorSelecionado() && (dados.papel !== 'ADMIN' || !dados.ativo)) {
      this.erro.set(MENSAGEM_ULTIMO_ADMINISTRADOR); this.confirmacao.set(null);
      this.edicaoForm.patchValue({ papel: 'ADMIN', ativo: true });
      this.edicaoForm.enable(); this.aplicarProtecaoAdministrador();
      return false;
    }
    return true;
  }

  private bloqueado() { return this.enviando() || this.carregando() || this.incerto() || this.acessoNegado() || !this.carregada(); }

  private limparSenhas() {
    this.novoForm.controls.senha.reset(''); this.novoForm.controls.confirmacao.reset('');
    this.senhaForm.reset({ senha: '', confirmacao: '' });
  }

  private limparEditor() {
    this.modo.set(null); this.selecionado.set(null); this.confirmacao.set(null);
    this.novoForm.reset({ nome: '', email: '', cpf: '', senha: '', confirmacao: '', papel: 'USER' });
    this.edicaoForm.reset({ nome: '', email: '', papel: 'USER', ativo: true });
    this.senhaForm.reset({ senha: '', confirmacao: '' });
    this.novoForm.enable(); this.edicaoForm.enable(); this.senhaForm.enable();
  }

  private tratarAcesso(e: ErroApi) {
    if (e.status === 401 && !this.sessao.obterToken()) { this.loginPendente = true; this.encaminharLogin(); }
    if (e.status === 403) { this.acessoNegado.set(true); this.usuarios.set([]); this.limparEditor(); }
  }

  private encerrarSessao() { this.sessao.limpar(); this.loginPendente = true; }
  private encaminharLogin() {
    if (!this.loginPendente || this.enviando() || this.destroyRef.destroyed) return;
    this.loginPendente = false;
    void this.router.navigate(['/login']);
  }
}
