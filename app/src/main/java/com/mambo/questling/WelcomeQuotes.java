package com.mambo.questling;
final class WelcomeQuotes {
    static final String[] LINES={
      "Tiny steps make giant leaves.",
      "One rep, one page, one little win.",
      "You don't need a perfect day to grow.",
      "A small quest is still a quest!",
      "Your future self is cheering for you.",
      "Let's make today a tiny adventure.",
      "You're growing, even on slow days.",
      "Start small. Sprouts do it all the time.",
      "Curiosity looks good on you.",
      "One good try is a win in my book.",
      "A little focus goes a long way.",
      "Progress is made of tiny moments.",
      "Hey, adventurer! What's our quest?",
      "Your brain deserves a breather too.",
      "A fresh page is waiting for you.",
      "Do what you can, with what you have.",
      "Little effort, big heart.",
      "The garden grows at its own pace.",
      "Your next win starts with one step.",
      "It's okay to begin again.",
      "One brave attempt beats zero perfect plans.",
      "Learning is a superpower in training.",
      "Wobbly first steps are still steps.",
      "Take a breath. Then pick one quest.",
      "A few minutes can make a difference.",
      "You can be a beginner and still be awesome.",
      "Small wins make a lovely adventure.",
      "I'm rooting for you. Literally!",
      "No rush, little explorer.",
      "Keep your curiosity watered.",
      "Today is a new leaf.",
      "Even heroes take snack breaks.",
      "Your effort is worth noticing.",
      "Practice makes things a little easier.",
      "A calm mind is part of the quest.",
      "Grow at your own pace. You're doing fine."
    };
    static int next(int previous){return Math.floorMod(previous+1,LINES.length);}
    static int expression(int index){return Math.floorMod(index,6);}
}
