import com.kage.reader.ui.BookmarkGroups;
import com.kage.reader.database.*;
import java.util.*;
public final class BookmarkGroupsTest {
    static MangaRecord title(long id,String source,String name) {
        MangaRecord m = new MangaRecord(source,"title-"+id,name); m.id=id; return m;
    }
    static BookmarkRecord mark(long id,MangaRecord m,String chapter,int page,long at) {
        BookmarkRecord b=new BookmarkRecord(); b.id=id;b.manga=m;b.chapterId=chapter;
        b.chapterName=chapter;b.pageIndex=page;b.createdAt=at;return b;
    }
    static void check(boolean ok,String message) { if(!ok)throw new AssertionError(message); }
    public static void main(String[] args) {
        MangaRecord a=title(1,"asura","Same title"), b=title(2,"other","Same title");
        BookmarkRecord old=mark(10,a,"Chapter 1",3,100), latest=mark(11,a,"Chapter 2",17,300);
        BookmarkRecord anotherPage=mark(12,a,"Chapter 2",21,200), other=mark(13,b,"Chapter 1",0,250);
        List<BookmarkRecord> original=Arrays.asList(old,other,null,anotherPage,new BookmarkRecord(),latest);
        List<BookmarkGroups.Group> groups=BookmarkGroups.group(original);
        check(groups.size()==2,"one cover per database title; same names on different sources isolated");
        check(groups.get(0).manga.id==1 && groups.get(1).manga.id==2,"titles newest first");
        check(groups.get(0).marks.size()==3 && groups.get(1).marks.size()==1,"all saved pages retained, title isolation");
        check(groups.get(0).marks.get(0)==latest && groups.get(0).marks.get(2)==old,"chapters newest first");
        check(groups.get(0).marks.get(0).pageIndex==17 && groups.get(0).marks.get(0).chapterId.equals("Chapter 2"),"exact saved-page routing payload retained");
        check(groups.get(0).marks.get(1).pageIndex==21,"different pages in same chapter are not lost");
        check(original.get(0)==old,"grouping never mutates source list");
        check(BookmarkGroups.group(null).isEmpty() && BookmarkGroups.group(Collections.emptyList()).isEmpty(),"empty states");
        check(BookmarkGroups.group(Arrays.asList(old,other,anotherPage)).get(0).manga.id==2,"newest title updates after deleting latest bookmark");
        System.out.println("PASS: bookmark title grouping, isolation, newest ordering, exact saved pages, empty states, deletion ordering");
    }
}
