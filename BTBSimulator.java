package Demo;

import javax.swing.*;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.DefaultHighlighter;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import java.util.ArrayList;
import java.util.HashMap;   
import java.util.List;
import java.util.Map; 
import java.util.Random;

public class BTBSimulator {
	// 图形界面组件（GUI Components）
    private JFrame frame;                // 主窗口
    private JTextArea codeInputArea;     // 代码输入框
    private JTextArea codeDisplayArea;   // 代码显示框（只读）
    private JTable btbTable;             // BTB表格
    private DefaultTableModel btbModel;  // BTB表格的数据模型
    private JLabel statusLabel;          // 执行状态
    private JLabel pcLabel;              // PC值
    private JLabel cycleLabel;           // 周期数
    private JLabel statsLabel;           // 统计信息
    private JButton loadButton;          // 加载程序
    private JButton stepButton;          // 单步执行
    private JButton runButton;           // 运行/暂停
    private JButton resetButton;         // 重置
    private JButton testButton;          // 测试用例
    private Timer runTimer;              // 自动运行计时器

    // 模拟器状态（Simulation State）
    /*程序指令program：用List<String[]>存储，每个指令是长度为 5 的数组，元素依次为：
	 *instr[0]：指令地址（如0x00400000）
	 *instr[1]：操作码（如beq、addi）
	 *instr[2]：操作数（如$t0, $zero, loop2）
	 *instr[3]：标签（如loop1:）
	 *instr[4]：是否为分支指令（true/false的字符串形式）
     */
    private List<String[]> program;      // 存储程序指令（每个元素是字符串数组，包含地址、操作码等）
    private String[][] btbEntries;       // BTB缓冲区（二维数组，存储分支预测信息）
    private String pc;                   // 程序计数器（当前执行的指令地址）
    private boolean lastPredictionCorrect; // 上一次分支预测是否正确
    private int cycle;                   // 执行周期数
    private Map<String, Integer> stats;  // 统计数据（分支数、预测数等）
    private Random random;               // 随机数生成器（用于模拟分支结果）
    private int[] registers = new int[32]; // 32个寄存器


    public BTBSimulator () {
        // 初始化模拟器状态
        initSimulatorState();

        // 创建主窗口
        frame = new JFrame("BTBSimulator");
        frame.setSize(1000, 700);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setLocationRelativeTo(null);
        frame.setLayout(new BorderLayout());

        // 创建界面组件
        codeInputArea = createCodeInputArea();
        codeDisplayArea = createCodeDisplayArea();
        btbTable = createBTBTable();
        statusLabel = createStatusLabel();
        pcLabel = new JLabel("PC: 0x00400000");
        cycleLabel = new JLabel("周期: 0");
        statsLabel = new JLabel("统计: 分支: 0, 预测: 0, 准确率: 0%");
        loadButton = createLoadButton();
        stepButton = createStepButton();
        runButton = createRunButton();
        resetButton = createResetButton();
        testButton = createTestButton();
        runTimer = createRunTimer();

        // 添加组件到窗口
        addComponentsToFrame();

        // 显示窗口
        frame.setVisible(true);
    }

    private void initSimulatorState() {
        btbEntries = new String[8][3]; // 8个条目，每个条目[标签, 目标地址, 是否跳转]
        pc = "0x00400000";
        cycle = 0;
        random = new Random();
        
     // 初始化统计数据（使用HashMap存储键值对）
        stats = new HashMap<>();
        stats.put("branches", 0);       // 分支指令总数
        stats.put("predictions", 0);     // 预测次数
        stats.put("correct", 0);         // 正确预测次数
        stats.put("hits", 0);            // BTB命中次数
        stats.put("misses", 0);          // BTB未命中次数
        stats.put("non-branches", 0);     // 非分支指令次数
    }

    private JTextArea createCodeInputArea() {
        JTextArea area = new JTextArea(15, 40);
        area.setFont(new Font("Monospaced", Font.PLAIN, 14));
        area.setText(
                "main:\n" +
                "    addi $t0, $zero, 5      \n" +
                "    addi $t1, $zero, 3      \n" +
                "loop1:\n" +
                "    beq $t0, $zero, loop2   \n" +
                "    addi $t0, $t0, -1       \n" +
                "    j loop1                 \n" +
                "loop2:\n" +
                "    bne $t1, $zero, branch1 \n" +
                "    addi $v0, $zero, 10     \n" +
                "    j end                   \n" +
                "branch1:\n" +
                "    addi $t1, $t1, -1      \n" +
                "    bne $t1, $zero, branch2 \n" +
                "    j loop2                \n" +
                "branch2:\n" +
                "    j branch1              \n" +
                "end:\n" +
                "    addi $v0, $zero, 10    "
        );
        return area;
    }

    private JTextArea createCodeDisplayArea() {
        JTextArea area = new JTextArea(15, 40);
        area.setEditable(false);
        area.setFont(new Font("Monospaced", Font.PLAIN, 14));
        return area;
    }

    private JTable createBTBTable() {
        btbModel = new DefaultTableModel(new Object[]{"索引", "地址标签", "目标地址", "预测跳转"}, 0);
        JTable table = new JTable(btbModel);
        table.getColumnModel().getColumn(0).setPreferredWidth(40);
        table.getColumnModel().getColumn(1).setPreferredWidth(120);
        table.getColumnModel().getColumn(2).setPreferredWidth(120);
        table.getColumnModel().getColumn(3).setPreferredWidth(80);
        return table;
    }

    private JLabel createStatusLabel() {
        JLabel label = new JLabel("准备就绪");
        label.setHorizontalAlignment(JLabel.CENTER);
        label.setFont(new Font("宋体", Font.BOLD, 18));
        label.setForeground(Color.BLUE);
        return label;
    }


    private JButton createLoadButton() {
        JButton button = new JButton("加载程序");
        button.addActionListener(e -> loadProgram());
        return button;
    }

    private JButton createStepButton() {
        JButton button = new JButton("单步执行");
        button.addActionListener(e -> {
            if (isProgramFinished()) {
                JOptionPane.showMessageDialog(frame, "程序执行完成!");
                return;
            }
            step();
            updateUI();
        });
        return button;
    }

    private JButton createRunButton() {
        JButton button = new JButton("运行");
        button.addActionListener(e -> toggleRun());
        return button;
    }

    private JButton createResetButton() {
        JButton button = new JButton("重置");
        button.addActionListener(e -> resetSimulation());
        return button;
    }

    private JButton createTestButton() {
        JButton button = new JButton("测试用例");
        button.addActionListener(e -> runTestProgram());
        return button;
    }

    private Timer createRunTimer() {
        return new Timer(500, e -> {
            if (isProgramFinished()) {
                runTimer.stop();
                runButton.setText("运行");
                statusLabel.setText("执行完成");
                return;
            }
            step();
            updateUI();
        });
    }

    private void addComponentsToFrame() {
        // 左侧面板：代码输入和显示
        JSplitPane leftSplitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
        leftSplitPane.setTopComponent(new JScrollPane(codeInputArea));
        leftSplitPane.setBottomComponent(new JScrollPane(codeDisplayArea));
        leftSplitPane.setDividerLocation(250);
        leftSplitPane.setBorder(BorderFactory.createTitledBorder("程序区"));

        // 右侧面板：BTB表格
        JScrollPane btbScrollPane = new JScrollPane(btbTable);
        btbScrollPane.setBorder(BorderFactory.createTitledBorder("分支目标缓冲区 (BTB)"));

        // 中间分割面板
        JSplitPane middleSplitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        middleSplitPane.setLeftComponent(leftSplitPane);
        middleSplitPane.setRightComponent(btbScrollPane);
        middleSplitPane.setDividerLocation(500);
        // 底部控制面板
        JPanel controlPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controlPanel.setBorder(BorderFactory.createTitledBorder("控制区"));
        controlPanel.add(loadButton);
        controlPanel.add(stepButton);
        controlPanel.add(runButton);
        controlPanel.add(resetButton);
        controlPanel.add(testButton);
        controlPanel.add(pcLabel);
        controlPanel.add(cycleLabel);
        controlPanel.add(statsLabel);

        // 添加所有组件到主窗口
        frame.add(middleSplitPane, BorderLayout.CENTER);
        frame.add(statusLabel, BorderLayout.NORTH);
        frame.add(controlPanel, BorderLayout.SOUTH);
    }

    private int getRegisterValue(int index) {
        return registers[index];
    }

    private void setRegisterValue(int index, int value) {
        registers[index] = value;
    }
    
    private int getRegisterIndex(String regName) {
        switch (regName.trim().toLowerCase()) {
            case "$zero": return 0;
            case "$at":   return 1;
            case "$v0":   return 2;
            case "$t0":   return 8;  // $t0~$t7 → 8~15
            case "$t1":	  return 9;
            case "$s0":   return 16; // $s0~$s7 → 16~23
            case "$ra":   return 31;
            default:      return -1; // 错误处理
        }
    }
    
    private void loadProgram() {
        // 从输入框获取代码
        String code = codeInputArea.getText();
        
        // 检查代码是否为空（去除前后空格后判断）
        if (code.trim().isEmpty()) {
            JOptionPane.showMessageDialog(frame, "程序代码不能为空!");
            return;
        }

        try {
            program = parseProgram(code);// 解析代码为指令列表
            updateCodeDisplay();		// 更新界面显示：将解析后的指令显示在代码区域
            updateBTBDisplay();			// 更新BTB表格显示（初始为空）
            updateStats();				// 更新统计信息（重置为0）

            // 重置模拟器状态
            pc = "0x00400000";         		// 设置PC为初始地址
            cycle = 0;                		// 重置周期数
            pcLabel.setText("PC: " + pc); 	// 更新PC标签显示
            cycleLabel.setText("周期: " + cycle); // 更新周期标签显示
            
            // 更新状态标签，显示程序已加载
            statusLabel.setText("程序已加载 准备执行");
            statusLabel.setForeground(Color.BLUE); // 设置标签颜色为蓝色
            
        } catch (Exception ex) {
            // 捕获解析过程中的异常（如语法错误）
            JOptionPane.showMessageDialog(frame, "加载程序错误: " + ex.getMessage(),
                    "错误", JOptionPane.ERROR_MESSAGE);
            ex.printStackTrace(); 		// 打印堆栈跟踪信息（用于调试）
        }
    }

    private List<String[]> parseProgram(String code) {
        List<String[]> program = new ArrayList<>(); 	// 存储解析后的指令
        Map<String, String> labels = new HashMap<>();   // 存储标签对应的地址（如loop1: -> 0x00400010）

        // 第一遍扫描：提取标签地址
        String[] lines = code.split("\n"); 	// 按行分割代码
        int address = 0x00400000; 			// 初始地址
        for (String line : lines) {
            line = line.trim(); 			// 去除行首尾空格
            if (line.isEmpty()) continue; 	// 跳过空行

            if (line.endsWith(":")) { 		// 如果是标签行（如loop1:）
                String label = line.substring(0, line.length() - 1); // 提取标签名（去掉冒号）
                labels.put(label, String.format("0x%08x", address)); // 存储标签对应的地址（8位十六进制）
            } else {
                address += 4; 				// 非标签行，地址增加4字节
            }
        }

        // 第二遍扫描：生成指令数组
        address = 0x00400000; 			// 重置地址，重新遍历代码
        String currentLabel = null; 	// 当前处理的标签（用于记录指令所属标签）
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;

            if (line.endsWith(":")) { 	// 记录当前标签（后续指令属于该标签）
                currentLabel = line.substring(0, line.length() - 1);
                continue;
            }

            // 分割操作码和操作数（按空格分割，最多分割为3部分）
            String[] parts = line.split("\\s+", 3);
            String opcode = parts[0]; 							// 操作码（如beq、addi）
            String operands = parts.length > 1 ? parts[1] : ""; // 操作数（可能为空）
            if (parts.length > 2) operands += " " + parts[2]; 	// 处理多操作数情况

            // 将操作数中的标签替换为地址（如将loop2替换为0x00400020）
            for (Map.Entry<String, String> entry : labels.entrySet()) {
                operands = operands.replace(entry.getKey(), entry.getValue());
            }

            // 判断是否为分支指令（操作码匹配beq、bne、j等）
            boolean isBranch = opcode.matches("beq|bne|j|jr|jal");
            // 创建指令数组，添加到program列表
            program.add(new String[]{
                String.format("0x%08x", address), 	// 地址
                opcode, 							// 操作码
                operands, 							// 操作数
                currentLabel, 						// 标签（如loop1）
                String.valueOf(isBranch) 			// 是否分支（转为字符串）
            });

            address += 4; // 地址递增4字节
            currentLabel = null; // 重置当前标签
        }

        return program;
    }

    private void toggleRun() {
        if (runTimer.isRunning()) {
            runTimer.stop();
            runButton.setText("运行");
            statusLabel.setText("已暂停");
            statusLabel.setForeground(Color.ORANGE);
        } else {
            if (isProgramFinished()) {
                JOptionPane.showMessageDialog(frame, "程序执行完成! 请重置后重新运行。");
                return;
            }
            runTimer.start();
            runButton.setText("暂停");
            statusLabel.setText("运行中...");
            statusLabel.setForeground(Color.GREEN);
        }
    }

    private void resetSimulation() {
        initSimulatorState();
        loadProgram();
    }

    private void runTestProgram() {
        codeInputArea.setText(
                "main:\n" +
                "    addi $t0, $zero, 3      \n" +		//外循环计数器
                "check_branch:\n"+
                "    beq  $t0, $zero, end		\n"+
                "    addi  $v0, $zero, 1		\n"+	
                "outer_loop:\n" +
                "    addi $t1, $zero, 3       \n" + 	//内循环计数器
                "inner_loop:\n" +
                "    addi $t1, $t1, -1       \n" +  	//内循环递减
                "    bne $t1, $zero, inner_loop \n" +	// 情况1-4都会出现
                "    addi $t0, $t0, -1       \n" +		// 外循环递减
                "    bne $t0, $zero, outer_loop\n" +
                "    j end                   \n" + 		// 情况5: 非条件分支
                "end:\n" +
                "    addi $v0, $v0, 1      "			//不会被执行的指令
        );
        loadProgram();
    }

    private void step() { // 单步执行方法
        if (program == null || program.isEmpty()) return; // 确保程序已加载

        cycle++; // 周期数+1
        String[] current = findInstructionByAddress(pc); // 根据PC查找当前指令

        if (current == null) { // PC无效（超出程序范围）
            pc = null; // 标记程序结束
            return;
        }

        boolean isBranch = Boolean.parseBoolean(current[4]); // 获取是否为分支指令（字符串转布尔）
        if (isBranch) {
            handleBranch(current); // 处理分支指令
            stats.put("branches", stats.get("branches") + 1); // 分支数+1
        } else {
            executeNonBranch(current);
            pc = incrementAddress(pc);
            stats.put("non-branches", stats.get("non-branches") + 1); // 非分支数+1
        }
    }
    
    private void executeNonBranch(String[] instr) {
    	String address = instr[0]; 	// 分支指令地址
        String opcode = instr[1]; 	// 操作码
        String operands = instr[2]; // 操作数
        
        // 处理 addi $t0, $zero, 1
        if (opcode.equals("addi")) {
            String[] ops = operands.split(",");
            int regDst = getRegisterIndex(ops[0].trim());
            int regSrc = getRegisterIndex(ops[1].trim());
            int imm = Integer.parseInt(ops[2].trim());
            System.out.println(imm);
            int value =getRegisterValue(regSrc) + imm;
            setRegisterValue(regDst, value);
        }
    }

    private void handleBranch(String[] instr) {
        String address = instr[0]; 	// 分支指令地址
        String opcode = instr[1]; 	// 操作码
        String operands = instr[2]; // 操作数

        String[] entry = lookupBTB(address); 							// 在BTB中查找该分支的预测信息
        boolean actualTaken = evaluateBranch(opcode, operands); 		// 计算实际是否跳转
        String actualTarget = calculateTargetAddress(opcode, operands); // 计算实际目标地址

        if (entry != null) { // BTB命中
            stats.put("hits", stats.get("hits") + 1); 					// 命中次数+1
            boolean predictedTaken = Boolean.parseBoolean(entry[2]); 	// 预测是否跳转
            String predictedTarget = entry[1]; 							// 预测目标地址
            // 判断预测是否正确
            lastPredictionCorrect = (predictedTaken == actualTaken) && 
                (!predictedTaken || predictedTarget.equals(actualTarget));
            if(!lastPredictionCorrect) {
            	removeFromBTB(pc);
            }
        } else { // BTB未命中
            stats.put("misses", stats.get("misses") + 1); 	// 未命中次数+1
            pc = incrementAddress(address); 				// 初始预测不跳转（PC递增）
            lastPredictionCorrect = !actualTaken; 			// 未命中时，预测错误（假设不跳转）
            System.out.println("actualTaken="+actualTaken);
            System.out.println("lastPredictionCorrect="+lastPredictionCorrect);
            if (actualTaken) { // 如果实际跳转，更新BTB
            	updateBTB(address, actualTarget, actualTaken);
            }
        }

        stats.put("predictions", stats.get("predictions") + 1); // 预测次数+1
        if (lastPredictionCorrect) {
            stats.put("correct", stats.get("correct") + 1); // 正确预测次数+1
        }
        pc = actualTaken ? actualTarget:incrementAddress(address);
    }

    private void removeFromBTB(String pc) {
        int index = getBTBIndex(pc);
        if (btbEntries[index] != null && pc.equals(btbEntries[index][0])) {
            btbEntries[index] = null;
        }
    }
    
    private String[] lookupBTB(String pc) {
        int index = getBTBIndex(pc);
        String[] entry = btbEntries[index];
        return (entry != null && entry[0] != null && entry[0].equals(pc)) ? entry : null;
    }

    private void updateBTB(String pc, String target, boolean taken) {
        int index = getBTBIndex(pc);
        String[] entry = btbEntries[index];

        if (entry == null || !pc.equals(entry[0])) {
            if (isBTBFull()) {
                int randomIndex = random.nextInt(8);
                btbEntries[randomIndex] = new String[]{pc, target, String.valueOf(taken)};
            } else {
                btbEntries[index] = new String[]{pc, target, String.valueOf(taken)};
            }
        } else {
            entry[1] = target;
            entry[2] = String.valueOf(taken);
            System.out.println(entry[2]);
        }
    }

    private int getBTBIndex(String pc) {
        String hexAddr = pc.substring(2);               
        int addr = Integer.parseInt(hexAddr, 16);
        int hash = (addr >> 2) ^ (addr >>> 16);         
        return hash & (btbEntries.length - 1);
    }

    private boolean isBTBFull() {
        for (String[] entry : btbEntries) {
            if (entry == null || entry[0] == null) return false;
        }
        return true;
    }

    private String incrementAddress(String addr) {
        int value = Integer.parseInt(addr.substring(2), 16);
        return "0x" + String.format("%08x", value + 4);
    }

    private String[] findInstructionByAddress(String addr) {
        if (program == null) return null;
        for (String[] instr : program) {
            if (instr[0].equals(addr)) {
                return instr;
            }
        }
        return null;
    }

    private boolean evaluateBranch(String opcode, String operands) {
        if (opcode.matches("j|jr|jal")) {
            return true;
        }

        // 条件分支指令：解析寄存器并比较值
        String[] ops = operands.split(",");
        if (ops.length >= 3) {
            int reg1 = getRegisterIndex(ops[0].trim()); // 如 $t0 → 8
            int reg2 = getRegisterIndex(ops[1].trim()); // 如 $t1 → 9
            int val1 = getRegisterValue(reg1);
            int val2 = getRegisterValue(reg2);
            System.out.println(val1+" "+val2);

            switch (opcode) {
                case "beq":  return val1 == val2; // 相等则跳转
                case "bne":  return val1 != val2; // 不等则跳转
            }
        }

        return random.nextBoolean();
    }

    private String calculateTargetAddress(String opcode, String operands) {
        String[] ops = operands.split(",");
        switch (opcode) {
            case "j": case "jal":
                return ops[0].trim();
            case "beq": case "bne":
                return ops[ops.length - 1].trim();
            case "jr":
                int addr = Integer.parseInt(pc.substring(2), 16);
                return "0x" + String.format("%08x", addr + 4);
            default:
                return incrementAddress(pc);
        }
    }

    private boolean isProgramFinished() {
        return pc == null || findInstructionByAddress(pc) == null;
    }

    private void updateCodeDisplay() {
        StringBuilder sb = new StringBuilder();
        if (program == null) return;

        for (String[] instr : program) {
            String highlight = instr[0].equals(pc) ? "==> " : "    ";
            sb.append(String.format("%s%-10s: %-6s %-20s %s\n",
                    highlight,
                    instr[0],
                    instr[1],
                    instr[2],
                    instr[3] != null ? "# " + instr[3] : ""));
        }
        codeDisplayArea.setText(sb.toString());
        highlightCurrentInstruction();
    }

    private void highlightCurrentInstruction() {
        int index = -1;
        if (program == null || pc == null) return;

        for (int i = 0; i < program.size(); i++) {
            if (program.get(i)[0].equals(pc)) {
                index = i;
                break;
            }
        }

        if (index >= 0) {
            try {
                codeDisplayArea.getHighlighter().removeAllHighlights();
                int start = codeDisplayArea.getLineStartOffset(index);
                int end = codeDisplayArea.getLineEndOffset(index);
                codeDisplayArea.getHighlighter().addHighlight(
                        start, end, new DefaultHighlighter.DefaultHighlightPainter(Color.YELLOW));
                codeDisplayArea.setCaretPosition(start);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private void updateBTBDisplay() {
        btbModel.setRowCount(0);
        for (int i = 0; i < 8; i++) {
            String[] entry = btbEntries[i];
            if (entry != null && entry[0] != null) {
                btbModel.addRow(new Object[]{
                        i, entry[0], entry[1], "true".equals(entry[2]) ? "是" : "否"
                });
            } else {
                btbModel.addRow(new Object[]{i, "空", "空", "无"});
            }
        }
    }

    private void updateStats() {
        int branches = stats.get("branches");
        int predictions = stats.get("predictions");
        int correct = stats.get("correct");
        int hits = stats.get("hits");
        int misses = stats.get("misses");

        double accuracy = predictions > 0 ? (double) correct / predictions * 100 : 0;
        double hitRate = (hits + misses) > 0 ? (double) hits / (hits + misses) * 100 : 0;

        statsLabel.setText(String.format("统计: 分支: %d, 预测: %d, 准确率: %.1f%%, BTB命中率: %.1f%%",
                branches, predictions, accuracy, hitRate));
    }

    private void updateUI() {
        pcLabel.setText("PC: " + (pc != null ? pc : "N/A"));
        cycleLabel.setText("周期: " + cycle);
        updateCodeDisplay();
        updateBTBDisplay();
        updateStats();

        if (program != null && pc != null) {
            String[] current = findInstructionByAddress(pc);
            if (current != null && Boolean.parseBoolean(current[4])) {
                statusLabel.setText("执行分支指令");
                statusLabel.setForeground(Color.GREEN);
            } else {
                statusLabel.setText("执行非分支指令");
                statusLabel.setForeground(Color.BLUE);
            }
        }
    }
    
    public static void main(String[] args) {
        new BTBSimulator();
    }
    
}
