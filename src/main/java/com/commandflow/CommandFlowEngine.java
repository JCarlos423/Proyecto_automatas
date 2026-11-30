package com.commandflow;

import com.commandflow.CommandFlowException.Phase;
import com.commandflow.ir.IrGenerator;
import com.commandflow.ir.IrInstruction;
import com.commandflow.lexer.Lexer;
import com.commandflow.lexer.Token;
import com.commandflow.optimizer.Optimizer;
import com.commandflow.parser.Ast;
import com.commandflow.parser.Parser;
import com.commandflow.semantic.Device;
import com.commandflow.semantic.SemanticAnalyzer;
import com.commandflow.semantic.SymbolTable;
import com.commandflow.vm.DeviceRepository;
import com.commandflow.vm.EmailService;
import com.commandflow.vm.ExecutionResult;
import com.commandflow.vm.VirtualMachine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Orquesta el pipeline completo:
 * léxico → sintáctico (AST) → semántico → IR → optimización → ejecución → persistencia.
 * El procesamiento del lenguaje queda separado de la ejecución (la VM solo recibe IR).
 */
public final class CommandFlowEngine {

    private static final int MAX_SOURCE = 5000;

    private final SymbolTable table;
    private final DeviceRepository repo;
    private final VirtualMachine vm;

    public CommandFlowEngine(SymbolTable table, EmailService email, DeviceRepository repo) {
        this.table = table;
        this.repo = repo;
        this.vm = new VirtualMachine(table, email, repo);
        repo.sync(table);
    }

    /** Procesa un programa y devuelve un informe con el resultado de cada fase. */
    public synchronized Map<String, Object> process(String source, boolean optimize) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("ok", false);
        r.put("fase", null);
        r.put("error", null);
        String summary = source.strip().replace("\r", "").replace("\n", " ⏎ ");
        if (summary.length() > 200) summary = summary.substring(0, 200) + "…";

        try {
            if (source.length() > MAX_SOURCE) {
                throw new CommandFlowException(Phase.LEXICO, 1, "El programa excede " + MAX_SOURCE + " caracteres.");
            }
            List<Token> tokens = new Lexer(source).tokenize();
            r.put("tokens", tokens.stream().filter(t -> t.type() != com.commandflow.lexer.TokenType.EOF).map(Token::toString).toList());

            Ast.Program ast = new Parser(tokens).parse();
            r.put("ast", Ast.render(ast));

            r.put("semantico", new SemanticAnalyzer(table).analyze(ast));

            List<IrInstruction> ir = new IrGenerator().generate(ast);
            r.put("ir", ir.stream().map(IrInstruction::toString).toList());

            List<IrInstruction> toRun = ir;
            if (optimize) {
                Optimizer.Result opt = new Optimizer().optimize(ir);
                toRun = opt.code();
                r.put("irOptimizado", toRun.stream().map(IrInstruction::toString).toList());
                r.put("optimizaciones", opt.log());
            }

            ExecutionResult exec = vm.run(toRun);
            r.put("salida", exec.messages());
            if (!exec.ok()) throw new CommandFlowException(Phase.EJECUCION, 1, exec.error());

            r.put("ok", true);
            repo.logEvent("EJECUCION", summary, true);
        } catch (CommandFlowException e) {
            r.put("fase", e.phase().label);
            r.put("error", e.formatted());
            repo.logEvent("ERROR " + e.phase().label.toUpperCase(), summary + "  →  " + e.getMessage(), false);
        }
        r.put("dispositivos", devices());
        return r;
    }

    public synchronized List<Map<String, Object>> devices() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Device d : table.all()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", d.id());
            m.put("tipo", d.type().name());
            m.put("estado", d.state());
            m.put("operaciones", d.type().operations());
            list.add(m);
        }
        return list;
    }

    public List<Map<String, Object>> history() { return repo.history(50); }

    public synchronized void reset() {
        table.resetAll();
        table.all().forEach(repo::saveDevice);
        repo.clearHistory();
    }

    public String storage() { return repo.description(); }
}
