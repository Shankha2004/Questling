package com.mambo.questling;
public class QuizJsonSmoke {
    private static void expectFailure(String s)throws Exception {
        try{GroqQuiz.parse(s);throw new AssertionError("Bad quiz accepted");}catch(org.json.JSONException expected){}
    }
    public static void main(String[] args)throws Exception {
        QuizBank.Question q=GroqQuiz.parse("{\"question\":\"What does FIFO mean?\",\"options\":[\"First in first out\",\"Stack\",\"Heap\",\"Array\"],\"correct_index\":0}");
        if(!q.correct("First in first out")||q.correct("Stack")||q.options.size()!=4)throw new AssertionError("Quiz parse");
        expectFailure("{\"question\":\"x\",\"options\":[\"a\",\"b\",\"c\",\"d\"],\"correct_index\":4}");
        expectFailure("{\"question\":\"x\",\"options\":[\"a\",\"a\",\"c\",\"d\"],\"correct_index\":1}");
        expectFailure("{\"question\":\"x\",\"options\":[\"a\",\"b\"],\"correct_index\":0}");
        expectFailure("not json");
        System.out.println("PASS: 5 simulated AI-response validation checks; no live API request");
    }
}
