
import { Component, inject, ChangeDetectorRef, ViewChild } from '@angular/core';
import { AbstractControl, FormBuilder, FormGroup, FormGroupDirective, Validators, ReactiveFormsModule } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatNativeDateModule, MAT_DATE_LOCALE } from '@angular/material/core';
import { MatButtonModule } from '@angular/material/button';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { MatTabsModule } from '@angular/material/tabs';
import { MatIconModule } from '@angular/material/icon';
import { MatDividerModule } from '@angular/material/divider';
import { AgendamentoService } from '../../services/agendamento';
import { ThemeService } from '../../services/theme.service';
import { CommonModule, DOCUMENT } from '@angular/common';
import { DiaDisponivelService } from '../../services/dia-disponivel.service';
import { ServicoService, Servico } from '../../services/servico.service';
import { BarbeiroService, Barbeiro } from '../../services/barbeiro.service';
import { forkJoin, Subscription } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DestroyRef } from '@angular/core';

@Component({
  selector: 'app-agendamento',
  imports: [
    ReactiveFormsModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatDatepickerModule,
    MatNativeDateModule,
    MatButtonModule,
    MatSnackBarModule,
    MatTabsModule,
    MatIconModule,
    MatDividerModule,
    CommonModule,
  ],
  templateUrl: './agendamento.html',
  styleUrl: './agendamento.css',
  providers: [
    { provide: MAT_DATE_LOCALE, useValue: 'pt-BR' }
  ]
})
export class Agendamento {

  form: FormGroup;
  @ViewChild(FormGroupDirective) private formDirective?: FormGroupDirective;
  horariosDisponiveis: string[] = [];
  diasExcecao: Set<string> = new Set();
  diasBloqueados: Set<string> = new Set();
  filtroDataFn: (data: Date | null) => boolean = () => true;
  servicos: Servico[] = [];
  barbeiros: Barbeiro[] = [];
  carregandoCatalogo = true;
  carregandoHorarios = false;
  enviando = false;
  erroCatalogo = false;
  erroHorarios = false;
  calendarioPronto = false;
  readonly hoje = new Date();
  private consultaCatalogo?: Subscription;
  private consultaHorarios?: Subscription;
  private consultaCalendario?: Subscription;
  private destroyRef = inject(DestroyRef);
  activeTab: number = 0;
  private themeService = inject(ThemeService);
  readonly mapsUrl = this.lerLocalizacao(inject(DOCUMENT));

  private lerLocalizacao(doc: Document): string | null {
    const valor = doc.querySelector('meta[name="alquimista-maps-url"]')?.getAttribute('content')?.trim();
    if (!valor) return null;
    try {
      const url = new URL(valor);
      return url.origin === 'https://maps.app.goo.gl' &&
        /^\/[a-zA-Z0-9]+$/.test(url.pathname) &&
        !url.username && !url.password && !url.search && !url.hash ? url.href : null;
    } catch { return null; }
  }

  constructor(
    private fb: FormBuilder,
    private agendamentoService: AgendamentoService,
    private diaDisponivelService: DiaDisponivelService,
    private servicoService: ServicoService,
    private barbeiroService: BarbeiroService,
    private snackBar: MatSnackBar,
    private cdr: ChangeDetectorRef
  ) {
    this.form = this.fb.group({
      nomeCliente: ['', [Validators.required, Validators.maxLength(100), Validators.pattern(/.*\S.*/)]],
      telefoneCliente: ['', [Validators.required, (control: AbstractControl) => {
        const valor = String(control.value ?? '');
        const digitos = valor.replace(/\D/g, '');
        return /^[0-9()+\s-]+$/.test(valor) && (digitos.length === 10 || digitos.length === 11 || ((digitos.length === 12 || digitos.length === 13) && digitos.startsWith('55'))) ? null : { telefoneInvalido: true };
      }]],
      barbeiroId: ['', Validators.required],
      servicoId: ['', Validators.required],
      data: ['', Validators.required],
      horario: ['', Validators.required]
    });

    this.carregarCatalogo();
    this.atualizarFiltroData();

    this.form.get('barbeiroId')?.valueChanges.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((barbeiroId) => {
      this.consultaCalendario?.unsubscribe();
      this.diasExcecao.clear();
      this.diasBloqueados.clear();
      this.calendarioPronto = false;
      this.form.patchValue({ data: null }, { emitEvent: false });
      this.atualizarFiltroData();
      this.onDataOuBarbeiroChange();

      if (!barbeiroId) return;
      this.consultaCalendario = forkJoin({
        liberacoes: this.diaDisponivelService.listarPorBarbeiro(barbeiroId),
        bloqueios: this.agendamentoService.getDiasBloqueados(barbeiroId)
      }).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
        next: ({ liberacoes, bloqueios }) => {
          this.diasExcecao = new Set(liberacoes.map(d => d.data));
          this.diasBloqueados = new Set(bloqueios);
          this.calendarioPronto = true;
          this.atualizarFiltroData();
          this.cdr.markForCheck();
        },
        error: () => {
          // A consulta de horários continua sendo a fonte de verdade.
          this.calendarioPronto = true;
          this.atualizarFiltroData();
          this.snackBar.open('Não foi possível carregar o calendário. Consulte os horários por data.', 'Fechar', { duration: 4000 });
          this.cdr.markForCheck();
        }
      });
    });

    this.form.get('servicoId')?.valueChanges.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => this.onDataOuBarbeiroChange());
    this.form.get('data')?.valueChanges.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => this.onDataOuBarbeiroChange());
  }

  carregarCatalogo() {
    if (this.enviando) return;
    this.consultaCatalogo?.unsubscribe();
    this.carregandoCatalogo = true;
    this.erroCatalogo = false;
    this.consultaCatalogo = forkJoin({
      barbeiros: this.barbeiroService.listarAtivos(),
      servicos: this.servicoService.listarAtivos()
    }).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: ({ barbeiros, servicos }) => {
        this.barbeiros = barbeiros;
        this.servicos = servicos;
        this.carregandoCatalogo = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.erroCatalogo = true;
        this.carregandoCatalogo = false;
        this.cdr.markForCheck();
      }
    });
  }

  get temaEscuro(): boolean {
    return this.themeService.darkMode;
  }

  toggleTema() {
    this.themeService.toggle();
  }

  private atualizarFiltroData() {
    this.filtroDataFn = (data: Date | null): boolean => {
      if (!data || !this.calendarioPronto) return false;
      const dataISO = this.formatarData(data);
      if (dataISO < this.formatarData(this.hoje) || this.diasBloqueados.has(dataISO)) return false;
      return data.getDay() !== 0 || this.diasExcecao.has(dataISO);
    };
  }

  onDataOuBarbeiroChange() {
    this.consultaHorarios?.unsubscribe();
    this.horariosDisponiveis = [];
    this.erroHorarios = false;
    this.carregandoHorarios = false;
    this.form.patchValue({ horario: '' }, { emitEvent: false });
    const { data, barbeiroId, servicoId } = this.form.getRawValue();

    if (!barbeiroId || !data || !servicoId || !this.filtroDataFn(data)) return;

    this.carregandoHorarios = true;
    this.consultaHorarios = this.agendamentoService.getHorariosDisponiveis(data, barbeiroId, servicoId)
      .pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
        next: (horarios) => {
          this.horariosDisponiveis = horarios;
          this.carregandoHorarios = false;
          this.cdr.markForCheck();
        },
        error: () => {
          this.erroHorarios = true;
          this.carregandoHorarios = false;
          this.cdr.markForCheck();
        }
      });
  }

  horariosManha(): string[] {
    return this.horariosDisponiveis.filter(
      h => parseInt(h.split(':')[0]) < 12
    );
  }

  horariosTarde(): string[] {
    return this.horariosDisponiveis.filter(h => {
      const hora = parseInt(h.split(':')[0]);
      return hora >= 12 && hora < 18;
    });
  }

  horariosNoite(): string[] {
    return this.horariosDisponiveis.filter(
      h => parseInt(h.split(':')[0]) >= 18
    );
  }

  confirmar() {
    if (this.enviando) return;
    if (this.carregandoCatalogo || this.erroCatalogo || this.form.invalid || this.carregandoHorarios || !this.horariosDisponiveis.includes(this.form.value.horario)) {
      this.form.markAllAsTouched();
      this.snackBar.open('Preencha todos os campos!', 'Fechar', {
        duration: 3000
      });
      return;
    }

    const {
      nomeCliente,
      telefoneCliente,
      barbeiroId,
      servicoId,
      data,
      horario
    } = this.form.value;

    const dataHora = `${this.formatarData(data)}T${horario.substring(0, 5)}:00`;

    const payload = {
      nomeCliente: nomeCliente.trim(),
      telefoneCliente: telefoneCliente.trim(),
      barbeiroId,
      servicoId,
      dataHora
    };

    this.enviando = true;
    this.form.disable({ emitEvent: false });
    this.agendamentoService.criar(payload).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => {
        this.snackBar.open('Agendamento realizado com sucesso! ✅', 'Fechar', {
          duration: 4000
        });

        this.enviando = false;
        this.form.enable({ emitEvent: false });
        if (this.formDirective) this.formDirective.resetForm();
        else this.form.reset();
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.enviando = false;
        this.form.enable({ emitEvent: false });
        const mensagem = [0, 500, 502, 503, 504].includes(err.status)
          ? 'Não foi possível confirmar o resultado da reserva. Consulte a barbearia antes de reservar outro horário.'
          : err.error?.erro ?? 'Erro ao agendar. Tente novamente.';

        this.snackBar.open(mensagem, 'Fechar', {
          duration: 4000
        });

        this.onDataOuBarbeiroChange();
        this.cdr.markForCheck();
      }
    });
  }

  private formatarData(data: Date): string {
    const d = new Date(data);
    const ano = d.getFullYear();
    const mes = String(d.getMonth() + 1).padStart(2, '0');
    const dia = String(d.getDate()).padStart(2, '0');

    return `${ano}-${mes}-${dia}`;
  }
}
