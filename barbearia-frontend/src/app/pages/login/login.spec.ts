import { ComponentFixture, TestBed } from '@angular/core/testing';

import { Login } from './login';
import { AuthService } from '../../services/auth.service';
import { of } from 'rxjs';
import { vi } from 'vitest';

describe('Login', () => {
  let component: Login;
  let fixture: ComponentFixture<Login>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Login],
    }).compileComponents();

    fixture = TestBed.createComponent(Login);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('marca os campos obrigatórios ao tentar entrar sem preencher', () => {
    component.entrar();
    expect(component.form.get('usuario')?.touched).toBe(true);
    expect(component.form.get('senha')?.touched).toBe(true);
    expect(component.carregando).toBe(false);
  });

  it('recupera senha somente com confirmação igual e volta ao login', () => {
    const auth = TestBed.inject(AuthService);
    const reset = vi.spyOn(auth, 'recuperarSenha').mockReturnValue(of(undefined));
    const logout = vi.spyOn(auth, 'logout').mockImplementation(() => {});
    component.alternarRecuperacao();
    component.recuperacaoForm.setValue({usuario:'teste', codigo:'codigo-ficticio', novaSenha:'senha-ficticia-nova', confirmacao:'outra'});
    component.recuperarSenha();
    expect(reset).not.toHaveBeenCalled();
    component.recuperacaoForm.get('confirmacao')?.setValue('senha-ficticia-nova');
    component.recuperarSenha();
    expect(reset).toHaveBeenCalledWith('teste', 'codigo-ficticio', 'senha-ficticia-nova');
    expect(logout).toHaveBeenCalled();
    expect(component.recuperando).toBe(false);
    expect(component.mensagem).toContain('Senha redefinida');
    expect(component.recuperacaoForm.get('codigo')?.value).toBeNull();
  });

  it('não exibe retorno ao agendamento e mantém recuperação de senha', () => {
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('a[href="/"]')).toBeNull();
    expect(fixture.nativeElement.textContent).toContain('Esqueci minha senha');
    component.alternarRecuperacao();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Voltar ao login');
    expect(fixture.nativeElement.querySelector('a[href="/"]')).toBeNull();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
