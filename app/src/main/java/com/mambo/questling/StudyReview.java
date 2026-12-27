package com.mambo.questling;

import java.util.*;
import java.util.regex.*;

/** Local topic/source quiz and OCR evidence gate. No photograph is uploaded. */
final class StudyReview {
    static final int MAX_MATERIAL=12000;
    private static final Set<String> STOP=new HashSet<>(Arrays.asList(
        "the","this","that","these","those","with","from","have","has","had","will","would","could","should","there","their","they","then","than","when","what","which","where","whose","while","about","into","using","used","use","your","you","our","some","such","only","also","more","most","each","both","other","like","does","doing","done","work","study","studied","learning","learn","practice","problem","concept","topic","chapter","notes","question","answer","page","video","website","example","examples","explain","correct","following","code","coding","program","programming","computer","science","student","today","result","results","value","values","number","numbers","first","second","next","last","return","true","false","none","class","public","private","static","void","int","string","include","main","case","break","else","for","and","that","not","are","was","were","can","all","one","two","its","out","get","set","new","end","start","make","please","http","https","www","com","home","login","menu","contact","privacy","terms","copyright","cookies","subscribe","read"));
    static final class Evidence {
        final boolean passed;
        final String reason;
        final List<String> matches;
        Evidence(boolean ok,String reason,List<String> matches){passed=ok;this.reason=reason;this.matches=matches;}
    }
    static final class Check {
        final String topic;
        final ArrayList<String> anchors,related,sourceHashes;
        Check(String t,Collection<String> a,Collection<String> r,Collection<String> h){
            topic=t;anchors=new ArrayList<>(a);related=new ArrayList<>(r);sourceHashes=new ArrayList<>(h);
        }
    }
    static String norm(String text){
        if(text==null)return "";
        return text.toLowerCase(Locale.ROOT).replace("c++","cpp").replace("c#","csharp").replaceAll("[^\\p{L}\\p{N}]+"," ").trim().replaceAll("\\s+"," ");
    }
    static LinkedHashSet<String> words(String text){
        LinkedHashSet<String> out=new LinkedHashSet<>();
        for(String w:norm(text).split(" "))if((w.length()>=3||Arrays.asList("dp","ai","ml","ip","os","db","io","js","ui","lr").contains(w))&&!STOP.contains(w)&&!w.matches("[0-9]+"))out.add(w);
        return out;
    }
    static boolean contains(String text,String term){
        if(term==null||term.isEmpty())return false;
        String t=norm(term);
        return !t.isEmpty()&&(" "+text+" ").contains(" "+t+" ");
    }
    static boolean broad(String topic){
        String t=norm(topic);
        return t.isEmpty()||Arrays.asList("dsa","data structures and algorithms","data structures","python","dbms","computer networks","ai ml","ai","ml","cpp","c","aptitude","math","mathematics","coding","programming","study","custom","other","ai generated chapter").contains(t)||words(t).isEmpty();
    }
    private static String[] aliases(String topic){
        String t=norm(topic);
        if(t.contains("binary search"))return new String[]{"binary search","mid","middle","sorted","low","high","left half","right half","logarithmic"};
        if(t.contains("sliding window"))return new String[]{"sliding window","window","substring","frequency","shrink","expand","maxfreq","left","right","contiguous"};
        if(t.contains("dynamic programming")||t.equals("dp"))return new String[]{"dynamic programming","dp","memoization","memo","tabulation","subproblem","recurrence","state"};
        if(t.contains("kadane"))return new String[]{"kadane","subarray","maxsum","currsum","maximum sum","prefix","contiguous"};
        if(t.contains("recursion")||t.contains("recursive"))return new String[]{"recursion","recursive","base case","call stack","factorial","recursive call"};
        if(t.contains("linked list"))return new String[]{"linked list","node","head","pointer","nextnode","nullptr","tail","link"};
        if(t.contains("stack"))return new String[]{"stack","lifo","push","pop","peek","top","monotonic"};
        if(t.contains("queue"))return new String[]{"queue","fifo","enqueue","dequeue","front","rear"};
        if(t.contains("breadth first")||t.equals("bfs"))return new String[]{"breadth first","bfs","queue","visited","level","adjacency","shortest path"};
        if(t.contains("depth first")||t.equals("dfs"))return new String[]{"depth first","dfs","visited","recursion","stack","adjacency","backtrack"};
        if(t.contains("hash")||t.contains("dictionary"))return new String[]{"hash","hashmap","unordered map","dictionary","key","bucket","collision","frequency"};
        if(t.contains("array"))return new String[]{"array","vector","index","element","contiguous","bounds","size"};
        if(t.contains("sorting")||t.contains("sort"))return new String[]{"sort","sorting","merge","partition","pivot","swap","comparison","ascending","descending"};
        if(t.contains("sql join")||t.contains("joins"))return new String[]{"join","inner join","left join","outer join","right join","matching rows","foreign key","on"};
        if(t.contains("subquer"))return new String[]{"subquery","subqueries","select","where","exists","nested","correlated","in","having"};
        if(t.contains("normalization")||t.contains("normalisation")||t.contains("bcnf")||t.contains("3nf"))return new String[]{"normalization","normalisation","functional dependency","bcnf","3nf","candidate key","decomposition","redundancy"};
        if(t.contains("handshake")||t.contains("tcp"))return new String[]{"tcp","handshake","syn","ack","syn ack","connection","sequence","transport"};
        if(t.contains("subnet"))return new String[]{"subnet","subnetting","mask","cidr","network address","broadcast","hosts","ipv4"};
        if(t.contains("python loop")||t.contains("for loop")||t.contains("while loop"))return new String[]{"loop","loops","range","iteration","continue","while","break","python"};
        if(t.contains("pointer"))return new String[]{"pointer","address","dereference","malloc","memory","array","nullptr"};
        if(t.contains("rag")||t.contains("retrieval augmented"))return new String[]{"rag","retrieval augmented generation","retrieval","embedding","vector","context","chunk","retriever"};
        if(t.contains("overfit"))return new String[]{"overfit","overfitting","training","validation","generalization","regularization","test data"};
        if(t.contains("average"))return new String[]{"average","mean","sum","observations","arithmetic","weighted average"};
        if(t.contains("percentage"))return new String[]{"percentage","percent","ratio","increase","decrease","fraction"};
        if(t.contains("photosynthesis"))return new String[]{"photosynthesis","chlorophyll","carbon dioxide","glucose","sunlight","oxygen","chloroplast"};
        return new String[0];
    }
    static String specificBankTopic(String topic){
        String t=norm(topic);
        for(String x:QuizBank.TOPICS)if(!broad(x)&&norm(x).equals(t))return x;
        if(t.contains("sliding window"))return "Sliding window";
        if(t.contains("binary search"))return "Binary search";
        if(t.contains("python loop")||t.contains("python for loop"))return "Python loops";
        if(t.contains("sql join")||t.equals("joins"))return "SQL joins";
        if(t.equals("recursive functions")||t.equals("recursion"))return "Recursion";
        return null;
    }
    static QuizBank.Question topicQuestion(String topic){
        String bank=specificBankTopic(topic);
        if(bank!=null)return QuizBank.question(new Quest("review","Review","STUDY",1,1,bank,"",""));
        String t=norm(topic);
        if(t.equals("stack")||t.equals("stacks"))return new QuizBank.Question("Which order does a stack follow?","LIFO","FIFO","Random","Sorted order");
        if(t.equals("queue")||t.equals("queues"))return new QuizBank.Question("Which order does a queue follow?","FIFO","LIFO","Random","Sorted order");
        if(t.equals("bfs")||t.contains("breadth first"))return new QuizBank.Question("Which data structure is normally used for BFS?","Queue","Stack","Heap","Set only");
        if(t.equals("dfs")||t.contains("depth first"))return new QuizBank.Question("Which data structure can implement recursive DFS?","Call stack","Queue","Priority queue","Sorted array only");
        if(t.contains("linked list"))return new QuizBank.Question("What links one node to the next in a singly linked list?","Next pointer","Array index","Heap order","Hash value");
        if(t.contains("dynamic programming")||t.equals("dp"))return new QuizBank.Question("What does memoization save?","Previously computed subproblem results","All input permutations","Unrelated random values","Only the final input");
        if(t.contains("kadane"))return new QuizBank.Question("What problem does Kadane's algorithm solve?","Maximum sum contiguous subarray","Shortest path in any graph","Sorting an array","Minimum spanning tree");
        if(t.contains("hash map")||t.contains("hashmap")||t.contains("hash table"))return new QuizBank.Question("What maps a key to a bucket in a hash table?","Hash function","Binary search","Queue","Recursion only");
        if(t.contains("tcp")&&t.contains("handshake"))return new QuizBank.Question("What are the three TCP connection-establishment messages?","SYN, SYN-ACK, ACK","ACK, FIN, SYN","FIN, FIN, ACK","GET, POST, ACK");
        if(t.contains("sql subquer"))return new QuizBank.Question("Where can a subquery commonly appear?","Inside another SQL query","Only in a table name","Only in a primary key declaration","Only in a file path");
        if(t.contains("overfit"))return new QuizBank.Question("What often signals overfitting?","High training accuracy but poor validation accuracy","Both training and validation always improve","No training data","Equal labels");
        if(t.contains("photosynthesis"))return new QuizBank.Question("Which pigment absorbs light for photosynthesis?","Chlorophyll","Hemoglobin","Melanin","Keratin");
        if(t.equals("average")||t.contains("arithmetic mean"))return new QuizBank.Question("If 5 numbers have a mean of 8, what is their sum?","40","13","8","5");
        return null;
    }
    static LinkedHashSet<String> anchors(String topic){
        LinkedHashSet<String> a=new LinkedHashSet<>();
        String t=norm(topic);if(!t.isEmpty())a.add(t);
        a.addAll(Arrays.asList(aliases(topic)));a.addAll(words(topic));
        return a;
    }
    static boolean topicRelated(String text,String topic){
        String n=norm(text);List<String> aw=new ArrayList<>(words(topic));
        if(contains(n,topic))return true;
        int alias=0;for(String a:aliases(topic))if(contains(n,a))alias++;
        if(alias>=2)return true;
        int hits=0;for(String w:aw)if(contains(n,w))hits++;
        return hits>=Math.min(2,Math.max(1,aw.size()))&&hits>0;
    }
    static QuizBank.Question sourceQuestion(String topic,String material){
        if(material==null||words(material).size()<6||!topicRelated(material,topic))return null;
        String text=material.trim().substring(0,Math.min(material.trim().length(),MAX_MATERIAL));
        String[] lines=text.split("(?<=[.!?;])\\s+|[\\r\\n]+");
        List<String> candidates=new ArrayList<>();
        for(String line:lines){line=line.trim().replaceAll("\\s+"," ");if(line.length()>=30&&line.length()<=320&&words(line).size()>=4&&topicRelated(line,topic))candidates.add(line);}
        if(candidates.isEmpty()){
            // OCR may have no punctuation. Use a bounded window around a relevant term.
            String[] tokens=text.split("\\s+");for(int i=0;i<tokens.length;i+=12){
                String bit=String.join(" ",Arrays.copyOfRange(tokens,i,Math.min(tokens.length,i+32)));
                if(bit.length()>=30&&bit.length()<=320&&words(bit).size()>=4&&topicRelated(bit,topic))candidates.add(bit);
            }
        }
        if(candidates.isEmpty())return null;
        Collections.shuffle(candidates);
        Set<String> topicWords=words(topic);
        for(String sentence:candidates){
            List<String> candidatesWords=new ArrayList<>(words(sentence));Collections.shuffle(candidatesWords);
            Set<String> keyTerms=new HashSet<>();for(String alias:aliases(topic))keyTerms.addAll(words(alias));
            candidatesWords.sort((a,b)->{
                int sa=(keyTerms.contains(a)?6:0)+(topicWords.contains(a)?-3:0)+Math.min(a.length(),12)/3;
                int sb=(keyTerms.contains(b)?6:0)+(topicWords.contains(b)?-3:0)+Math.min(b.length(),12)/3;
                return Integer.compare(sb,sa);
            });
            for(String word:candidatesWords){
                if(word.length()<3||word.length()>35)continue;
                Matcher m=Pattern.compile("(?i)(?<![\\p{L}\\p{N}])"+Pattern.quote(word)+"(?![\\p{L}\\p{N}])").matcher(sentence);
                if(!m.find())continue;
                String original=m.group();String blank=m.replaceAll("____");
                // Free-text recall, not unrelated random multiple choice.
                return new QuizBank.Question("Complete this line from your study material:\n\n"+blank,original);
            }
        }
        return null;
    }
    static Check createCheck(String topic,String material,QuizBank.Question q,Collection<String> hashes,Collection<String> aiKeywords){
        LinkedHashSet<String> a=anchors(topic),related=new LinkedHashSet<>();
        related.addAll(words(q.prompt));related.addAll(words(q.answer));
        if(aiKeywords!=null)for(String s:aiKeywords)related.addAll(words(s));
        if(material!=null&&!material.isEmpty()){
            for(String line:material.split("(?<=[.!?;])\\s+|[\\r\\n]+"))if(topicRelated(line,topic)){related.addAll(words(line));if(related.size()>80)break;}
            if(related.size()<8)related.addAll(words(material));
        }
        related.addAll(Arrays.asList(aliases(topic)));
        related.removeAll(a);
        return new Check(topic,a,new ArrayList<>(related).subList(0,Math.min(100,related.size())),hashes==null?Collections.emptyList():hashes);
    }
    static Evidence verify(Check c,String ocr,String hash){
        if(c==null||c.topic.trim().isEmpty())return new Evidence(false,"No current topic. Start the review again.",Collections.emptyList());
        if(hash!=null&&c.sourceHashes.contains(hash))return new Evidence(false,"That is the same photo used as study material. Submit your own notes or solution.",Collections.emptyList());
        Set<String> w=words(ocr);String n=norm(ocr);
        if(n.length()<24||w.size()<5)return new Evidence(false,"Not enough readable study text. Use a clear photo of your notes, worked solution or code.",Collections.emptyList());
        ArrayList<String> a=new ArrayList<>(),r=new ArrayList<>();
        for(String s:c.anchors)if(contains(n,s))a.add(s);
        for(String s:c.related)if(contains(n,s)&&!a.contains(s))r.add(s);
        String topicNorm=norm(c.topic);int topicHits=0;
        Set<String> tw=words(c.topic);for(String term:tw)if(contains(n,term))topicHits++;
        boolean topical=contains(n,topicNorm)||(tw.size()>1&&topicHits>=Math.min(2,tw.size()));
        int aliasHits=0;for(String alias:aliases(c.topic))if(contains(n,alias))aliasHits++;
        // Without explicit topic words, several independent source/question terms
        // can identify real code or notation (e.g. mid/low/high for binary search).
        boolean ok=(topical&&(r.size()>=1||aliasHits>=2))||(aliasHits>=3)||(r.size()>=4&&a.size()>=1);
        ArrayList<String> matches=new ArrayList<>(a);matches.addAll(r);
        if(!ok)return new Evidence(false,"Photo text doesn't match “"+c.topic+"” closely enough. Show the actual notes or solution.",matches);
        return new Evidence(true,"Relevant study text found.",matches);
    }
}
