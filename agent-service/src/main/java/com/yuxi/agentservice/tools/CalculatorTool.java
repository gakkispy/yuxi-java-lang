package com.yuxi.agentservice.tools;

import java.util.HashMap;
import java.util.Map;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;

import org.springframework.stereotype.Component;

import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;

/**
 * Calculator Tool - Perform mathematical calculations
 * 
 * Phase 2 Step 10: Tool Integration
 * Simple calculator using JavaScript engine
 */
@Slf4j
@Component
public class CalculatorTool {
    
    private final ScriptEngine scriptEngine;
    
    public CalculatorTool() {
        ScriptEngineManager manager = new ScriptEngineManager();
        this.scriptEngine = manager.getEngineByName("JavaScript");
    }
    
    /**
     * Calculate mathematical expression
     * 
     * @param expression Mathematical expression to evaluate (e.g., "2+3*4", "sqrt(16)")
     * @return Calculation result as string
     */
    @Tool("Perform mathematical calculations. Use this for arithmetic, algebra, or any mathematical operations.")
    public String calculate(String expression) {
        log.info("CalculatorTool.calculate: expression={}", expression);
        
        try {
            // Sanitize expression to prevent code injection
            String sanitized = sanitizeExpression(expression);
            Object evalResult = scriptEngine.eval(sanitized);
            log.info("Calculation result: {}", evalResult);
            return String.format("The result of '%s' is: %s", expression, evalResult);
        } catch (ScriptException e) {
            log.error("Calculation error: {}", e.getMessage());
            return "Error calculating expression '" + expression + "': " + e.getMessage();
        }
    }

    /**
     * Python-aligned calculator API: a, b, operation
     */
    @Tool("Calculate two numbers using add, subtract, multiply, divide operations.")
    public String calculateOperation(double a, double b, String operation) {
        log.info("CalculatorTool.calculateOperation: a={}, b={}, operation={}", a, b, operation);

        try {
            double value;
            switch (operation) {
                case "add":
                    value = a + b;
                    break;
                case "subtract":
                    value = a - b;
                    break;
                case "multiply":
                    value = a * b;
                    break;
                case "divide":
                    if (b == 0) {
                        return "Error calculating operation: divisor cannot be zero";
                    }
                    value = a / b;
                    break;
                default:
                    return "Error calculating operation: unsupported operation '" + operation
                        + "', supported: add, subtract, multiply, divide";
            }
            return String.format("The result of %s(%s, %s) is: %s", operation, a, b, value);
        } catch (Exception e) {
            log.error("Calculation operation error: {}", e.getMessage());
            return "Error calculating operation: " + e.getMessage();
        }
    }
    
    /**
     * Sanitize expression to prevent code injection
     */
    private String sanitizeExpression(String expression) {
        // Remove dangerous characters and keywords
        String sanitized = expression
            .replaceAll("[^0-9+\\-*/.()\\s]", "")
            .replaceAll("\\s+", " ")
            .trim();
        return sanitized;
    }
    
    /**
     * Get tool metadata
     */
    public Map<String, Object> getMetadata() {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("name", "calculator");
        metadata.put("description", "Perform mathematical calculations");
        metadata.put("parameters", Map.of(
            "expression", "Mathematical expression to evaluate (e.g., '2 + 2', '10 * 5')",
            "a", "First operand for operation mode",
            "b", "Second operand for operation mode",
            "operation", "Operation type: add, subtract, multiply, divide"
        ));
        return metadata;
    }
}
