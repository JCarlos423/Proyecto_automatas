package com.commandflow.ir;

import com.commandflow.parser.Ast;
import com.commandflow.semantic.DeviceType;

import java.util.ArrayList;
import java.util.List;

/** Traduce el AST (ya validado) a la representación intermedia. */
public final class IrGenerator {

    private final List<IrInstruction> code = new ArrayList<>();
    private int labels = 0;

    public List<IrInstruction> generate(Ast.Program program) {
        for (Ast.Stmt s : program.statements()) emit(s);
        code.add(IrInstruction.of(OpCode.HALT));
        return code;
    }

    private void emit(Ast.Stmt s) {
        switch (s) {
            case Ast.DeviceCommand c -> {
                if (c.operation().equals("CONSULTAR")) {
                    code.add(IrInstruction.of(OpCode.GET_STATE, c.device(), "REPORT"));
                } else {
                    code.add(IrInstruction.of(OpCode.SET_STATE, c.device(), DeviceType.resultingState(c.operation())));
                }
            }
            case Ast.SetValue v -> code.add(IrInstruction.of(OpCode.SET_STATE, v.device(), Ast.format(v.value())));
            case Ast.ListDevices l -> code.add(IrInstruction.of(OpCode.LIST_DEVICES));
            case Ast.Notify n -> code.add(IrInstruction.of(OpCode.NOTIFY, n.message()));
            case Ast.SendEmail e -> code.add(IrInstruction.of(OpCode.SEND_EMAIL, e.to(), e.message()));
            case Ast.If i -> {
                String end = "L" + (++labels);
                code.add(IrInstruction.of(OpCode.GET_STATE, i.condition().device()));
                code.add(IrInstruction.of(OpCode.COMPARE, i.condition().operator(), i.condition().operandText()));
                code.add(IrInstruction.of(OpCode.JUMP_IF_FALSE, end));
                emit(i.action());
                code.add(IrInstruction.of(OpCode.LABEL, end));
            }
        }
    }
}
