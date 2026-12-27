package com.mambo.questling;
import java.util.*;

final class QuizBank {
    static final class Question {
        final String prompt,answer;
        final List<String> options;
        List<String> evidenceKeywords=Collections.emptyList();
        Question(String p,String a,String... wrong){
            prompt=p;answer=a;options=new ArrayList<>();if(wrong.length>0){options.addAll(Arrays.asList(wrong));options.add(a);Collections.shuffle(options);}
        }
        boolean correct(String value){return normalize(answer).equals(normalize(value));}
        private static String normalize(String s){return s.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");}
    }
    static final String[] TOPICS={"Python","DSA","DBMS","Computer Networks","AI / ML","C / C++","Aptitude","Python loops","Sliding window","Binary search","SQL joins","Recursion","Custom","AI-generated chapter"};
    static Question question(Quest q){
        if(!q.prompt.trim().isEmpty()&&!q.answer.trim().isEmpty())return new Question(q.prompt,q.answer);
        Question[] list;
        switch(q.topic){
            case "Python": list=new Question[]{
              new Question("Which method adds one item to the end of a Python list?","append()","push()","addLast()","insertEnd()"),
              new Question("What is the result of len([2, 4, 6])?","3","2","6","0"),
              new Question("What data type stores unique items?","set","list","tuple","string"),
              new Question("What does range(1, 4) produce?","1, 2, 3","1, 2, 3, 4","0, 1, 2, 3","4 only"),
              new Question("How do you read a dictionary value with key 'price'?","product['price']","product[price]","product.price()","product('price')")};break;
            case "DSA":list=new Question[]{
              new Question("What is the time complexity of binary search on a sorted array?","O(log n)","O(n)","O(n²)","O(1)"),
              new Question("Which data structure follows FIFO?","Queue","Stack","Heap","Set"),
              new Question("What helps find a contiguous window with a condition?","Sliding window","Selection sort","Tree preorder","Topological sort"),
              new Question("For [1, 1, 0, 1], what is the longest consecutive run of 1s?","2","3","4","1"),
              new Question("Which traversal finds shortest path in an unweighted graph?","BFS","DFS always","Inorder","Heap sort")};break;
            case "DBMS":list=new Question[]{
              new Question("Which SQL clause filters grouped results?","HAVING","WHERE","ORDER BY","LIMIT"),
              new Question("What key uniquely identifies a row and cannot be NULL?","Primary key","Foreign key","Index only","Composite view"),
              new Question("Which join includes unmatched rows from the left table?","LEFT JOIN","INNER JOIN","CROSS JOIN","RIGHT JOIN"),
              new Question("Which aggregate computes the arithmetic mean?","AVG","COUNT","SUM","MIN")};break;
            case "Computer Networks":list=new Question[]{
              new Question("Which protocol translates domain names to IP addresses?","DNS","TCP","ARP","SMTP"),
              new Question("What is the internet protocol that is connection-oriented at the transport layer?","TCP","UDP","IP","ARP"),
              new Question("How many addresses are in an IPv4 /24 subnet?","256","24","254","128")};break;
            case "AI / ML":list=new Question[]{
              new Question("What does RAG retrieve to help a model answer?","Relevant external context","Random tokens","Only model weights","Screen recordings"),
              new Question("Which is a supervised learning task?","Predicting known labels","Unlabeled clustering","Pure random sampling","File compression"),
              new Question("What happens when a model overfits?","It memorizes training patterns and generalizes poorly","It always improves on test data","It loses all training data","Its labels disappear")};break;
            case "C / C++":list=new Question[]{
              new Question("What does *(a + i) mean when a points to an array?","a[i]","address of a itself","a + i as an integer value","always zero"),
              new Question("Which character terminates a C string?","Null character (\\0)","Space","Newline","Tab"),
              new Question("Which function frees memory allocated by malloc?","free()","delete[]","clear()","remove()")};break;
            case "Aptitude":list=new Question[]{
              new Question("If the average of five numbers is 8, what is their sum?","40","13","8","5"),
              new Question("What is 25% of 80?","20","25","40","60"),
              new Question("If a price drops from 100 to 80, what is the percentage decrease?","20%","25%","80%","10%")};break;
            case "Python loops":list=new Question[]{
              new Question("What does range(0, 3) generate?","0, 1, 2","1, 2, 3","0, 1, 2, 3","3"),
              new Question("What does print('*', end='') prevent?","A newline after each print","A star being printed","Loop iteration","All spaces"),
              new Question("Inside a loop, what does continue do?","Skips to the next iteration","Stops the entire program","Ends the loop","Returns the current value")};break;
            case "Sliding window":list=new Question[]{
              new Question("In a window with at most k zeros, when do we shrink from the left?","When zero count is greater than k","Whenever a one appears","Only at array end","When zero count equals zero"),
              new Question("What is the length of a window including l and r?","r - l + 1","r - l","l + r","r + 1"),
              new Question("In [1,1,0,1,0,1,1,1], what is the longest run after at most one zero flip?","5","3","6","8")};break;
            case "Binary search":list=new Question[]{
              new Question("What property does standard binary search rely on?","Sorted input","Random input","Equal values only","A linked list"),
              new Question("If target is greater than middle in ascending order, where do you search?","Right half","Left half","Both halves","Nowhere"),
              new Question("What is binary search's worst-case time on a sorted array?","O(log n)","O(n)","O(n log n)","O(n²)")};break;
            case "SQL joins":list=new Question[]{
              new Question("How do you count only matching right-table rows in a LEFT JOIN?","COUNT(right_table.id)","COUNT(*)","SUM(*)","AVG(*)"),
              new Question("Which join produces only matching rows?","INNER JOIN","LEFT JOIN","FULL JOIN","CROSS JOIN"),
              new Question("Which clause names the matching condition for a join?","ON","SELECT","ORDER BY","LIMIT")};break;
            case "Recursion":list=new Question[]{
              new Question("What prevents recursive calls from continuing forever?","Base case","A large input","A variable name","A print statement"),
              new Question("What stores unfinished function calls?","Call stack","Queue","Set","Hash table"),
              new Question("What is factorial(0)?","1","0","Undefined","10")};break;
            default:return null;
        }
        return list[new Random().nextInt(list.length)];
    }
}
