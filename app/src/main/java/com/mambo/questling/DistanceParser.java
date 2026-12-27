package com.mambo.questling;

import java.util.regex.*;
import java.util.Locale;

final class DistanceParser {
    /** Heuristic, not a signature or proof that the activity belongs to the user.
     *  Reject pace-like matches and require a distance unit. */
    static double kilometers(String text){
        if(text==null)return -1;
        Matcher m=Pattern.compile("(?i)(?<![\\d:.,/])([0-9]{1,3}(?:[.,][0-9]{1,3})?)\\s*(km|kilometers?|mi|miles?)(?![a-z/])").matcher(text);
        double best=-1;
        while(m.find()){
            try{
                double number=Double.parseDouble(m.group(1).replace(',','.'));
                String unit=m.group(2).toLowerCase(Locale.ROOT);
                if(unit.startsWith("mi"))number*=1.609344;
                if(number>0&&number<=500)best=Math.max(best,number);
            }catch(NumberFormatException ignored){}
        }
        return best;
    }
}
