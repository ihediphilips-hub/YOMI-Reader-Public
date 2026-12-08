package com.kage.reader.core;

/** Locale-stable numeric filename ordering: chapter 2 comes before chapter 10. */
public final class NaturalOrder implements java.util.Comparator<String> {
    public static final NaturalOrder INSTANCE=new NaturalOrder();
    @Override public int compare(String a,String b){int i=0,j=0;while(i<a.length()&&j<b.length()){
        char x=a.charAt(i),y=b.charAt(j);if(Character.isDigit(x)&&Character.isDigit(y)){int ai=i,bj=j;while(i<a.length()&&Character.isDigit(a.charAt(i)))i++;while(j<b.length()&&Character.isDigit(b.charAt(j)))j++;int n=new java.math.BigInteger(a.substring(ai,i)).compareTo(new java.math.BigInteger(b.substring(bj,j)));if(n!=0)return n;}
        else{int n=Character.compare(Character.toLowerCase(x),Character.toLowerCase(y));if(n!=0)return n;i++;j++;}
    }int n=Integer.compare(a.length()-i,b.length()-j);return n!=0?n:a.compareTo(b);}
}
