import { Component, ChangeDetectionStrategy, computed, signal, inject, DestroyRef, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AgendamentoService } from '../../services/agendamento';
import { ciclosRetorno, dataRetornoBR, ReservaFidelizacao, StatusRetorno } from './fidelizacao-utils';

@Component({
  selector: 'app-fidelizacao',
  imports: [CommonModule, FormsModule],
  templateUrl: './fidelizacao.html',
  styleUrl: './fidelizacao.css',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class Fidelizacao implements OnInit {
  private agenda = inject(AgendamentoService);
  private destroyRef = inject(DestroyRef);
  agendamentos = signal<readonly ReservaFidelizacao[]>([]);
  carregando = signal(false);
  erro = signal('');
  busca = signal('');
  filtro = signal<StatusRetorno | 'TODOS'>('TODOS');
  ciclos = computed(() => ciclosRetorno(this.agendamentos()));
  hoje = computed(() => this.ciclos().filter(c => c.status === 'HOJE').length);
  atrasados = computed(() => this.ciclos().filter(c => c.status === 'ATRASADO').length);
  proximos = computed(() => this.ciclos().filter(c => c.status === 'PROXIMO').length);
  semFrequencia = computed(() => this.ciclos().filter(c => c.status === 'SEM_FREQUENCIA').length);
  previstos = computed(() => this.ciclos().filter(c => c.status === 'PREVISTO').length);
  visiveis = computed(() => {
    const busca = this.busca().trim().toLocaleLowerCase('pt-BR');
    const filtro = this.filtro();
    return this.ciclos().filter(c => (filtro === 'TODOS' || c.status === filtro)
      && (!busca || (c.cliente + ' ' + c.profissional).toLocaleLowerCase('pt-BR').includes(busca)));
  });
  ngOnInit(): void { this.atualizar(); }
  atualizar(): void {
    if (this.carregando()) return;
    this.carregando.set(true);
    this.erro.set('');
    this.agenda.listarFidelizacao().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: dados => { this.agendamentos.set(dados); this.carregando.set(false); },
      error: () => { this.agendamentos.set([]); this.erro.set('Não foi possível consultar a fidelização. Tente atualizar a lista.'); this.carregando.set(false); }
    });
  }
  data = dataRetornoBR;
  rotulo(status: StatusRetorno): string {
    return { ATRASADO: 'Lembrete atrasado', HOJE: 'Retorno previsto hoje', PROXIMO: 'Nos próximos 7 dias', PREVISTO: 'Dentro do prazo', SEM_FREQUENCIA: 'Sem frequência definida' }[status];
  }
}
