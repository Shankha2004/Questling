package com.mambo.questling;
import org.junit.Test;
public class EngineSmokeTest {
    @Test public void studySourceAndProofRegression() throws Exception {StudyReviewSmoke.main(new String[0]);}
    @Test public void poseAndRunRegression(){EngineSmoke.main(new String[0]);}
    @Test public void aiJsonResponseValidation() throws Exception {QuizJsonSmoke.main(new String[0]);}
    @Test public void allBuiltInQuizTopicsProvideQuestions(){
        for(String topic:QuizBank.TOPICS){
            if(topic.equals("Custom")||topic.equals("AI-generated chapter"))continue;
            Quest q=new Quest("test","Test","STUDY",1,40,topic,"","");
            QuizBank.Question question=QuizBank.question(q);
            org.junit.Assert.assertNotNull(topic,question);
            org.junit.Assert.assertTrue(question.correct(question.answer));
            org.junit.Assert.assertFalse(question.correct("not a valid answer"));
            org.junit.Assert.assertEquals(4,question.options.size());
        }
    }
    @Test public void customQuestion(){
        Quest q=new Quest("test","Test","STUDY",1,40,"Custom","What is a stack?","LIFO");
        QuizBank.Question question=QuizBank.question(q);
        org.junit.Assert.assertTrue(question.correct(" lifo "));
        org.junit.Assert.assertFalse(question.correct("FIFO"));
        org.junit.Assert.assertTrue(question.options.isEmpty());
    }
}
