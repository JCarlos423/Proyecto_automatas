package com.commandflow.optimizer;

import com.commandflow.ir.IrInstruction;
import com.commandflow.ir.OpCode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Optimizaciones sobre bloques básicos del código intermedio.
 * Un bloque termina en cualquier "barrera": etiqueta, salto, lectura de estado, comparación
 * o instrucción con efecto externo (NOTIFY, SEND_EMAIL, LIST_DEVICES). Nada se elimina ni se
 * reordena a través de una barrera, así los efectos externos se conservan intactos.
 *
 *  1) Eliminación de instrucciones redundantes: SET_STATE d v repetido sin cambios entre medias.
 *  2) Eliminación de asignaciones sobrescritas: SET_STATE d v1 ... SET_STATE d v2 sin lectura entre medias.
 */
public final class Optimizer {

    public record Result(List<IrInstruction> code, List<String> log) {}

    public Result optimize(List<IrInstruction> input) {
        List<String> log = new ArrayList<>();
        List<IrInstruction> afterRedundant = removeRedundant(input, log);
        List<IrInstruction> afterOverwritten = removeOverwritten(afterRedundant, log);
        return new Result(afterOverwritten, log);
    }

    private static boolean isBarrier(OpCode op) {
        return op != OpCode.SET_STATE && op != OpCode.HALT;
    }

    // Optimización 1
    private List<IrInstruction> removeRedundant(List<IrInstruction> in, List<String> log) {
        List<IrInstruction> out = new ArrayList<>();
        Map<String, String> known = new HashMap<>();
        for (IrInstruction ins : in) {
            if (isBarrier(ins.op())) {
                known.clear();
            } else if (ins.op() == OpCode.SET_STATE) {
                if (ins.b().equals(known.get(ins.a()))) {
                    log.add("Redundante eliminada: " + ins + " (el dispositivo ya tenía ese valor)");
                    continue;
                }
                known.put(ins.a(), ins.b());
            }
            out.add(ins);
        }
        return out;
    }

    // Optimización 2
    private List<IrInstruction> removeOverwritten(List<IrInstruction> in, List<String> log) {
        boolean[] dead = new boolean[in.size()];
        Map<String, Integer> pending = new HashMap<>();
        for (int i = 0; i < in.size(); i++) {
            IrInstruction ins = in.get(i);
            if (isBarrier(ins.op())) {
                pending.clear();
            } else if (ins.op() == OpCode.SET_STATE) {
                Integer prev = pending.put(ins.a(), i);
                if (prev != null) {
                    dead[prev] = true;
                    log.add("Asignación sobrescrita eliminada: " + in.get(prev) + " (reemplazada por " + ins + ")");
                }
            }
        }
        List<IrInstruction> out = new ArrayList<>();
        for (int i = 0; i < in.size(); i++) if (!dead[i]) out.add(in.get(i));
        return out;
    }
}
