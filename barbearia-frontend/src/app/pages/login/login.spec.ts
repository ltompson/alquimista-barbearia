import { ComponentFixture, TestBed } from '@angular/core/testing';

import { Login } from './login';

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

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
