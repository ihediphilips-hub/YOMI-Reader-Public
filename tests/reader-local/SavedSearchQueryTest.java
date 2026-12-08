import com.kage.reader.ui.SavedSearchQuery;
public final class SavedSearchQueryTest {
    private static int checks;
    private static void check(boolean valid){checks++;if(!valid)throw new AssertionError("case "+checks);}
    public static void main(String[] args){
        check(SavedSearchQuery.matches("Solo Leveling",null,0,"solo"));
        check(SavedSearchQuery.matches("Solo Leveling",null,0," LEVELING "));
        check(!SavedSearchQuery.matches("Solo Leveling",null,0,"naruto"));
        check(SavedSearchQuery.matches("A Title","Chapter 10",12,"chapter 10"));
        check(SavedSearchQuery.matches("A Title","Chapter 10",12,"page 12"));
        check(!SavedSearchQuery.matches("A Title",null,0,"page 12"));
        check(SavedSearchQuery.matches(null,null,0,""));
        check(!SavedSearchQuery.matches(null,null,0,"missing"));
        check(SavedSearchQuery.matches("İSTANBUL",null,0,"stanbul"));
        check(SavedSearchQuery.matches("One Piece","Chapter 1",1,"page 1"));
        System.out.println("PASS: "+checks+" saved-search title/chapter/page filtering cases");
    }
}
