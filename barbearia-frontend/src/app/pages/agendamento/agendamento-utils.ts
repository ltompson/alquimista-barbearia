/** Formatação e divisão dos horários independentes da interface. */
export function duracaoLegivel(minutos: number): string {
    if (minutos < 60) return minutos + " min";
    const horas = Math.floor(minutos / 60),
      resto = minutos % 60;
    return horas + "h" + (resto ? String(resto).padStart(2, "0") : "");
  }

export function calcularFim(horario: string, minutos: number): string {
    const [h, m] = horario.split(":").map(Number);
    const fim = h * 60 + m + minutos;
    return (
      String(Math.floor(fim / 60)).padStart(2, "0") +
      ":" +
      String(fim % 60).padStart(2, "0")
    );
  }

export function filtrarTurno(horarios: readonly string[], inicio:number, fim:number): string[] {
  return horarios.filter(h => {const hora=Number(h.split(":")[0]);return hora>=inicio && hora<fim;});
}
