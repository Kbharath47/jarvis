package com.example.core;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Pure Java Core DSP & Polyglot Neural Kernel integrated directly with Jarvis Kotlin runtime.
 * Provides:
 *  - High-speed Jaro-Winkler phonetic similarity for Telugu/Tanglish/English voice transcripts
 *  - Real-time RMS audio envelope smoothing for 120Hz Dynamic Island & HUD waveform rendering
 *  - Multi-language Polyglot Code Blueprint Engine (Python, Java, Kotlin, C++, JavaScript, SQL, Bash)
 */
public final class StarkNeuralJavaKernel {

    private StarkNeuralJavaKernel() {
        // Static kernel utility
    }

    public static final class CodeBlueprint {
        public final String language;
        public final String title;
        public final String sourceCode;

        public CodeBlueprint(String language, String title, String sourceCode) {
            this.language = language;
            this.title = title;
            this.sourceCode = sourceCode;
        }
    }

    /**
     * Smooths incoming microphone dB amplitude using asymmetric attack/release envelope.
     */
    public static float smoothAudioEnvelope(float current, float target) {
        float clampedTarget = Math.max(0f, Math.min(1f, target));
        float alpha = clampedTarget > current ? 0.45f : 0.16f;
        return current + (clampedTarget - current) * alpha;
    }

    /**
     * Computes Jaro-Winkler similarity in [0.0, 1.0] for fuzzy bilingual app & command matching.
     */
    public static double jaroWinklerSimilarity(String s1Raw, String s2Raw) {
        if (s1Raw == null || s2Raw == null) return 0.0;
        String s1 = s1Raw.toLowerCase(Locale.ROOT).trim();
        String s2 = s2Raw.toLowerCase(Locale.ROOT).trim();
        if (s1.isEmpty() || s2.isEmpty()) return 0.0;
        if (s1.equals(s2)) return 1.0;

        int len1 = s1.length();
        int len2 = s2.length();
        int matchDistance = Math.max(len1, len2) / 2 - 1;
        if (matchDistance < 0) matchDistance = 0;

        boolean[] s1Matches = new boolean[len1];
        boolean[] s2Matches = new boolean[len2];

        int matches = 0;
        for (int i = 0; i < len1; i++) {
            int start = Math.max(0, i - matchDistance);
            int end = Math.min(i + matchDistance + 1, len2);
            for (int j = start; j < end; j++) {
                if (s2Matches[j]) continue;
                if (s1.charAt(i) != s2.charAt(j)) continue;
                s1Matches[i] = true;
                s2Matches[j] = true;
                matches++;
                break;
            }
        }
        if (matches == 0) return 0.0;

        double t = 0;
        int k = 0;
        for (int i = 0; i < len1; i++) {
            if (!s1Matches[i]) continue;
            while (!s2Matches[k]) k++;
            if (s1.charAt(i) != s2.charAt(k)) t += 1.0;
            k++;
        }
        t /= 2.0;

        double m = matches;
        double jaro = ((m / len1) + (m / len2) + ((m - t) / m)) / 3.0;

        int prefix = 0;
        int maxPrefix = Math.min(4, Math.min(len1, len2));
        for (int i = 0; i < maxPrefix; i++) {
            if (s1.charAt(i) == s2.charAt(i)) prefix++;
            else break;
        }
        return jaro + (prefix * 0.1 * (1.0 - jaro));
    }

    /**
     * Generates clean production-style code blueprints in Python, Java, Kotlin, C++, JS, SQL, or Bash
     * when offline or requested in the Polyglot Code Studio.
     */
    public static CodeBlueprint generateCodeBlueprint(String promptRaw) {
        String p = promptRaw == null ? "" : promptRaw.toLowerCase(Locale.ROOT);
        String lang = detectLanguage(p);

        switch (lang) {
            case "PYTHON":
                if (p.contains("api") || p.contains("server") || p.contains("flask") || p.contains("fast")) {
                    return new CodeBlueprint(
                        "PYTHON",
                        "stark_neural_api.py",
                        "from fastapi import FastAPI\n"
                            + "from pydantic import BaseModel\n\n"
                            + "app = FastAPI(title=\"Stark Neural Core\")\n\n"
                            + "class Command(BaseModel):\n"
                            + "    user: str = \"Tony Stark\"\n"
                            + "    query: str\n\n"
                            + "@app.post(\"/jarvis/execute\")\n"
                            + "async def execute(cmd: Command):\n"
                            + "    return {\"status\": \"ONLINE\", \"reply\": f\"Ready for {cmd.user}: {cmd.query}\"}"
                    );
                }
                return new CodeBlueprint(
                    "PYTHON",
                    "jarvis_neural_solver.py",
                    "import math\n"
                        + "from functools import lru_cache\n\n"
                        + "@lru_cache(maxsize=None)\n"
                        + "def fibonacci_neural(n: int) -> list[int]:\n"
                        + "    seq = [0, 1]\n"
                        + "    for _ in range(2, max(2, n)):\n"
                        + "        seq.append(seq[-1] + seq[-2])\n"
                        + "    return seq[:n]\n\n"
                        + "if __name__ == \"__main__\":\n"
                        + "    print(\"STARK MATRIX:\", fibonacci_neural(10))"
                );

            case "JAVA":
                return new CodeBlueprint(
                    "JAVA",
                    "StarkTelemetryNode.java",
                    "import java.util.*;\n\n"
                        + "public class StarkTelemetryNode {\n"
                        + "    public static List<Integer> quickSort(List<Integer> data) {\n"
                        + "        if (data.size() <= 1) return data;\n"
                        + "        int pivot = data.get(data.size() / 2);\n"
                        + "        List<Integer> left = new ArrayList<>(), eq = new ArrayList<>(), right = new ArrayList<>();\n"
                        + "        for (int v : data) {\n"
                        + "            if (v < pivot) left.add(v);\n"
                        + "            else if (v > pivot) right.add(v);\n"
                        + "            else eq.add(v);\n"
                        + "        }\n"
                        + "        List<Integer> merged = new ArrayList<>(quickSort(left));\n"
                        + "        merged.addAll(eq);\n"
                        + "        merged.addAll(quickSort(right));\n"
                        + "        return merged;\n"
                        + "    }\n"
                        + "}"
                );

            case "C++":
                return new CodeBlueprint(
                    "C++",
                    "arc_reactor_dsp.cpp",
                    "#include <iostream>\n"
                        + "#include <vector>\n"
                        + "#include <numeric>\n\n"
                        + "int main() {\n"
                        + "    std::vector<double> reactor_load{98.4, 99.1, 97.8, 100.0};\n"
                        + "    double avg = std::accumulate(reactor_load.begin(), reactor_load.end(), 0.0) / reactor_load.size();\n"
                        + "    std::cout << \"ARC REACTOR EFFICIENCY: \" << avg << \"%\\n\";\n"
                        + "    return 0;\n"
                        + "}"
                );

            case "JAVASCRIPT":
                return new CodeBlueprint(
                    "JAVASCRIPT",
                    "starkHudStream.js",
                    "export async function dispatchJarvisCommand(prompt, user = 'Tony Stark') {\n"
                        + "  const payload = { persona: 'FRIDAY', user, prompt, ts: Date.now() };\n"
                        + "  console.log('[STARK-LINK]', JSON.stringify(payload));\n"
                        + "  return { ok: true, target: user, command: prompt };\n"
                        + "}"
                );

            case "SQL":
                return new CodeBlueprint(
                    "SQL",
                    "stark_vault_query.sql",
                    "SELECT category, COUNT(*) AS executions, MAX(timestamp_ms) AS last_run\n"
                        + "FROM jarvis_activity_events\n"
                        + "WHERE status = 'EXECUTED'\n"
                        + "GROUP BY category\n"
                        + "ORDER BY executions DESC\n"
                        + "LIMIT 10;"
                );

            case "KOTLIN":
            default:
                return new CodeBlueprint(
                    "KOTLIN",
                    "StarkCoroutinesCore.kt",
                    "import kotlinx.coroutines.*\n"
                        + "import kotlinx.coroutines.flow.*\n\n"
                        + "fun streamTelemetry(): Flow<String> = flow {\n"
                        + "    var pulse = 98\n"
                        + "    while (true) {\n"
                        + "        emit(\"ARC_OUTPUT=${pulse}% • STATUS=OPTIMAL\")\n"
                        + "        pulse = if (pulse >= 100) 97 else pulse + 1\n"
                        + "        delay(500L)\n"
                        + "    }\n"
                        + "}"
                );
        }
    }

    public static List<CodeBlueprint> allFeaturedBlueprints() {
        return Arrays.asList(
            generateCodeBlueprint("python"),
            generateCodeBlueprint("java"),
            generateCodeBlueprint("kotlin"),
            generateCodeBlueprint("c++"),
            generateCodeBlueprint("javascript"),
            generateCodeBlueprint("sql")
        );
    }

    private static String detectLanguage(String p) {
        if (p.contains("python") || p.contains(".py") || p.contains("django") || p.contains("flask")) return "PYTHON";
        if (p.contains("javascript") || p.contains("typescript") || p.contains("node") || p.contains("react") || p.contains("js")) return "JAVASCRIPT";
        if (p.contains("c++") || p.contains("cpp")) return "C++";
        if (p.contains("sql") || p.contains("database") || p.contains("query")) return "SQL";
        if (p.contains("kotlin") || p.contains("compose")) return "KOTLIN";
        if (p.contains("java")) return "JAVA";
        return "PYTHON";
    }
}
