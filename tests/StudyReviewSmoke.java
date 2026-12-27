package com.mambo.questling;
import java.util.*;
public final class StudyReviewSmoke {
    static int checks=0;
    static void ok(boolean b,String message){checks++;if(!b)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        ok(StudyReview.broad("DSA")&&StudyReview.broad("Python")&&StudyReview.broad("Custom"),"broad subjects need actual topic");
        ok(!StudyReview.broad("Binary search"),"specific topic");
        QuizBank.Question binary=StudyReview.topicQuestion("Binary search");
        ok(binary!=null&&binary.options.size()==4&&binary.correct(binary.answer),"exact offline topic");
        ok(StudyReview.topicQuestion("unfamiliar precise advanced concept")==null,"unknown topic not silently replaced by random question");
        String source="Binary search operates on a sorted array. Compare the target with the middle element and discard the half that cannot contain it. The logarithmic time complexity comes from halving the search interval.";
        QuizBank.Question from=StudyReview.sourceQuestion("Binary search",source);
        ok(from!=null&&from.prompt.contains("____"),"question derived from actual source");
        ok(source.toLowerCase(Locale.ROOT).contains(from.answer.toLowerCase(Locale.ROOT)),"correct answer present in source");
        ok(!from.correct("totally unrelated answer"),"answer check");
        ok(StudyReview.sourceQuestion("Binary search","A wall is made of concrete and paint. The building contains windows, doors, bricks and floors.")==null,"unrelated source rejected");
        StudyReview.Check check=StudyReview.createCheck("Binary search",source,binary,Arrays.asList("bookhash"),Collections.emptyList());
        ok(!StudyReview.verify(check,"","wallhash").passed,"blank wall OCR rejected");
        ok(!StudyReview.verify(check,"The brown wall has paint and bricks with a concrete ceiling.","wallhash").passed,"unrelated photo text rejected");
        ok(!StudyReview.verify(check,"Binary search","tiny").passed,"topic title alone rejected");
        ok(StudyReview.verify(check,"Binary search works on a sorted array. Compare target to the middle element.","notes").passed,"relevant notes accepted");
        ok(StudyReview.verify(check,"int low=0; int high=n-1; while(low<=high){int mid=(low+high)/2; if(arr[mid]==target) return mid; }","code").passed,"actual code with concept aliases accepted");
        ok(!StudyReview.verify(check,"Binary search works on a sorted array. Compare target to middle element.","bookhash").passed,"exact book source image can't be reused");
        ok(!StudyReview.verify(null,"Binary search works on a sorted array. Compare target to middle element.","noquiz").passed,"no review context fails closed");
        String bio="Photosynthesis uses chlorophyll to absorb sunlight. Plants combine water and carbon dioxide to produce glucose and oxygen.";
        QuizBank.Question bq=StudyReview.sourceQuestion("Photosynthesis",bio);
        ok(bq!=null&&bq.correct(bq.answer),"noncoding chapter can generate relevant question");
        StudyReview.Check bc=StudyReview.createCheck("Photosynthesis",bio,bq,Collections.emptyList(),Collections.emptyList());
        ok(StudyReview.verify(bc,"Photosynthesis: chlorophyll absorbs sunlight and carbon dioxide is converted into glucose and oxygen.","notes2").passed,"biology notes accepted");
        ok(!StudyReview.verify(bc,"Binary search sorted array target middle element logarithmic complexity","wrong").passed,"other subject proof rejected");
        String html="<html><script>bad instructions</script><nav>Navigation login</nav><main><p>Binary search works on sorted arrays and halves the search interval.</p><p>The middle element is compared with the target.</p></main></html>";
        String extracted=StudyLink.extract(html);
        ok(extracted.contains("Binary search")&&!extracted.contains("bad instructions")&&!extracted.contains("Navigation"),"HTML text extracted without script/nav");
        ok(StudyLink.video("https://youtu.be/abc")&&!StudyLink.video("https://example.com/article"),"video URL recognized");
        String tracks="{\"captions\":{\"captionTracks\":[{\"baseUrl\":\"https://www.youtube.com/api/timedtext?x=y\",\"languageCode\":\"en\"}]}}";
        ok(StudyLink.captionTracks(tracks).getJSONObject(0).getString("languageCode").equals("en"),"caption track parser");
        String captions="{\"events\":[{\"segs\":[{\"utf8\":\"Binary search uses a sorted array.\"}]},{\"segs\":[{\"utf8\":\"Compare the middle element.\"}]}]}";
        ok(StudyLink.captionText(captions).contains("Compare the middle element"),"caption JSON to study text");
        ok(StudyLink.captionText("<transcript><text start='1'>A &amp; B are inputs.</text></transcript>").equals("A & B are inputs."),"caption XML fallback");
        QuizBank.Question ai=GroqQuiz.parse("{\"question\":\"Which algorithm halves a sorted search range?\",\"options\":[\"Binary search\",\"BFS\",\"DFS\",\"Insertion sort\"],\"correct_index\":0,\"evidence_keywords\":[\"sorted array\",\"mid\",\"interval\"]}");
        ok(ai.evidenceKeywords.size()==3&&ai.correct("Binary search"),"AI evidence keywords parsed");
        System.out.println("PASS: "+checks+" study-source and proof checks");
    }
}
