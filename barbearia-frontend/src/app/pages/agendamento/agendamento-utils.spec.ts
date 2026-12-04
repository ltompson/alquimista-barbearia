import { describe, expect, it } from "vitest";
import { duracaoLegivel, calcularFim, filtrarTurno } from "./agendamento-utils";

describe("Formatação de horários", () => {
  it("exibe duração de 45 e 90 minutos", () => {
    expect(duracaoLegivel(45)).toBe("45 min");
    expect(duracaoLegivel(90)).toBe("1h30");
    expect(duracaoLegivel(120)).toBe("2h");
  });
  it("calcula fim e separa os turnos", () => {
    expect(calcularFim("09:45",45)).toBe("10:30");
    const slots=["11:55:00","12:00:00","14:15:00"];
    expect(filtrarTurno(slots,12,18)).toEqual(["12:00:00","14:15:00"]);
    expect(slots).toHaveLength(3);
  });
});
