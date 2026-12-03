import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { Conta } from './conta';
import { AuthService } from '../../services/auth.service';

describe('Minha conta', () => {
  let fixture: ComponentFixture<Conta>;
  let c: Conta;
  let admin: boolean;
  const auth = {
    isAdmin: () => admin,
    alterarSenha: vi.fn(),
    gerarCodigoRecuperacao: vi.fn(),
    criarAdministrador: vi.fn(),
    logout: vi.fn()
  };
  beforeEach(async () => {
    vi.clearAllMocks();
    admin = true;
    await TestBed.configureTestingModule({
      imports: [Conta],
      providers: [provideRouter([]), {provide: AuthService, useValue: auth}]
    }).compileComponents();
    fixture = TestBed.createComponent(Conta);
    c = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('bloqueia confirmação divergente e encerra sessão após troca', () => {
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    c.senhaAtual = 'senha-ficticia-atual';
    c.novaSenha = 'senha-ficticia-nova';
    c.confirmacao = 'diferente';
    c.alterarSenha();
    expect(auth.alterarSenha).not.toHaveBeenCalled();
    c.confirmacao = c.novaSenha;
    auth.alterarSenha.mockReturnValue(of(undefined));
    c.alterarSenha();
    expect(auth.alterarSenha).toHaveBeenCalledWith('senha-ficticia-atual', 'senha-ficticia-nova');
    expect(auth.logout).toHaveBeenCalledTimes(1);
    expect(navegar).toHaveBeenCalledWith(['/admin/login'], {state:{senhaAlterada:true}});
    expect(c.novaSenha).toBe('');
  });

  it('exibe o código recebido, sem salvar em armazenamento e permite ocultá-lo', () => {
    auth.gerarCodigoRecuperacao.mockReturnValue(of({codigo:'codigo-ficticio'}));
    c.senhaCodigo = 'senha-ficticia-atual';
    c.gerarCodigo();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.conta-codigo code').textContent).toBe('codigo-ficticio');
    expect(c.senhaCodigo).toBe('');
    fixture.nativeElement.querySelector('.conta-codigo button').click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.conta-codigo')).toBeNull();
  });

  it('funcionário não recebe o formulário de criação nem envia a solicitação', () => {
    admin = false;
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).not.toContain('Novo administrador');
    c.criarAdministrador();
    expect(auth.criarAdministrador).not.toHaveBeenCalled();
  });

  it('cria outra conta apenas após confirmação e limpa as credenciais', () => {
    c.novoAdmin = {nome:'QA', usuario:'qa', senha:'senha-ficticia-nova', confirmacao:'diferente', senhaAtual:'senha-ficticia-atual'};
    c.criarAdministrador();
    expect(auth.criarAdministrador).not.toHaveBeenCalled();
    c.novoAdmin.confirmacao = c.novoAdmin.senha;
    auth.criarAdministrador.mockReturnValue(of({}));
    c.criarAdministrador();
    expect(auth.criarAdministrador).toHaveBeenCalledWith({nome:'QA', usuario:'qa', senha:'senha-ficticia-nova', senhaAtual:'senha-ficticia-atual'});
    expect(c.novoAdmin.senha).toBe('');
    expect(c.novoAdmin.senhaAtual).toBe('');
  });

  it('mostra erro de senha atual sem manter credenciais nos campos', () => {
    c.senhaCodigo = 'senha-errada';
    auth.gerarCodigoRecuperacao.mockReturnValue(throwError(() => ({error:{erro:'Senha atual incorreta.'}})));
    c.gerarCodigo();
    expect(c.erro).toBe('Senha atual incorreta.');
    expect(c.senhaCodigo).toBe('');
    expect(c.ocupado).toBe(false);
  });
});
