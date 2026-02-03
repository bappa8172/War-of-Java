package m.mygame.test.data;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

public class QuestionBank {

    public static class Question {
        public String id;
        public String title;
        public String difficulty;
        public String description;
        public String codeSnippet;
        public String expectedAnswer;
        public String explanation;
        public String[] options;
        public boolean isTheory;
        public int sector; // 1, 2, or 3

        public Question(String id, String title, String difficulty, String description, 
                        String codeSnippet, String expectedAnswer, String explanation, String[] options, boolean isTheory, int sector) {
            this.id = id;
            this.title = title;
            this.difficulty = difficulty;
            this.description = description;
            this.codeSnippet = codeSnippet;
            this.expectedAnswer = expectedAnswer;
            this.explanation = explanation;
            this.options = options;
            this.isTheory = isTheory;
            this.sector = sector;
        }
    }

    private static List<Question> allQuestions = new ArrayList<>();

    static {
        // --- SECTOR 1: THE RAM SLUMS (Basics: Variables, Data Types) ---
        allQuestions.add(new Question("s1_q1", "Data Identity", "JUNIOR", "Which type holds true/false?", "___ flag = false;", "boolean", "Boolean stores logic states.", new String[]{"int", "boolean", "char", "void"}, false, 1));
        allQuestions.add(new Question("s1_q2", "Integer Storage", "JUNIOR", "Store the value 42.", "___ num = 42;", "int", "Integers store whole numbers.", new String[]{"String", "boolean", "int", "float"}, false, 1));
        allQuestions.add(new Question("s1_q3", "Text Container", "JUNIOR", "Define a name.", "___ name = \"Unit-734\";", "String", "Strings hold text.", new String[]{"char", "String", "int", "bool"}, false, 1));
        allQuestions.add(new Question("s1_q4", "Memory Theory", "JUNIOR", "Where are Objects stored?", null, "Heap", "Objects live in the Heap.", new String[]{"Stack", "Heap", "HDD", "Cache"}, true, 1));

        // --- SECTOR 2: THE LOGIC GATES (Control Flow: If/Else) ---
        allQuestions.add(new Question("s2_q1", "Access Control", "DEBUGGER", "Allow access if admin.", "if (isAdmin ___ true)", "==", "Double equals checks equality.", new String[]{"=", "==", "<", ">"}, false, 2));
        allQuestions.add(new Question("s2_q2", "Else Logic", "DEBUGGER", "Handle the alternative.", "if (x > 5) { } ___ { }", "else", "Else executes if 'if' fails.", new String[]{"then", "else", "elif", "or"}, false, 2));
        allQuestions.add(new Question("s2_q3", "Logical AND", "DEBUGGER", "Both must be true.", "if (A ___ B)", "&&", "&& is Logical AND.", new String[]{"&", "&&", "||", "and"}, false, 2));
        allQuestions.add(new Question("s2_q4", "Boss: Switch", "HACKER", "Stop fall-through.", "case 1: run(); ___", "break;", "Break prevents executing the next case.", new String[]{"stop", "break;", "exit", "continue"}, false, 2));

        // --- SECTOR 3: THE LOOP HIGHWAY (Loops: For/While) ---
        allQuestions.add(new Question("s3_q1", "Infinite Power", "WARRIOR", "Run forever.", "while (___)", "true", "While(true) creates an infinite loop.", new String[]{"1", "true", "yes", "forever"}, false, 3));
        allQuestions.add(new Question("s3_q2", "Iteration", "WARRIOR", "Increment the counter.", "for(int i=0; i<10; ___)", "i++", "i++ increases i by 1.", new String[]{"i--", "i++", "i+1", "i"}, false, 3));
        allQuestions.add(new Question("s3_q3", "Array Traversal", "WARRIOR", "Get array size.", "for(int i=0; i < arr.___; i++)", "length", "Arrays have a length property.", new String[]{"size()", "length()", "length", "count"}, false, 3));
        allQuestions.add(new Question("s3_q4", "Do While", "ARCHITECT", "Run at least once.", "___ { code } while(cond);", "do", "Do-While guarantees one execution.", new String[]{"try", "do", "run", "for"}, false, 3));
    }

    public static Question getQuestionForSector(int sector) {
        List<Question> sectorQuestions = new ArrayList<>();
        for (Question q : allQuestions) {
            if (q.sector == sector) sectorQuestions.add(q);
        }
        if (sectorQuestions.isEmpty()) return null;
        return sectorQuestions.get(new Random().nextInt(sectorQuestions.size()));
    }
}