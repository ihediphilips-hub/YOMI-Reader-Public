package com.kage.reader.core;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.io.*;

/** SAF tree access, including create-folder support; no all-files permission is requested. */
public final class DownloadStorage {
    private DownloadStorage() {}
    public static File defaultRoot(Context c) throws IOException {
        File base=c.getExternalFilesDir(null);
        if(base==null)throw new IOException("App storage is unavailable. Choose a download folder.");
        File dir=new File(base,"downloads");
        if(!dir.isDirectory() && !dir.mkdirs())throw new IOException("Cannot create default download folder");
        return dir;
    }
    public static String describe(Context c,String tree) {
        if(tree==null || tree.isEmpty())return "Default · Android/data/"+c.getPackageName()+"/files/downloads";
        try {Uri u=Uri.parse(tree);return "Chosen folder · "+DocumentsContract.getDocumentId(root(u));}
        catch(Exception e){return "Chosen folder";}
    }
    private static Uri root(Uri tree){
        // Keep the persisted tree grant when a selected location is one of its subfolders.
        String id;
        try{id=DocumentsContract.getDocumentId(tree);}catch(IllegalArgumentException e){id=DocumentsContract.getTreeDocumentId(tree);}
        return DocumentsContract.buildDocumentUriUsingTree(tree,id);
    }
    private static Uri child(Context c,Uri tree,Uri parent,String name)throws IOException {
        Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getDocumentId(parent));
        try(Cursor cur=c.getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)) {
            if(cur==null)throw new IOException("Folder provider is unavailable");
            while(cur.moveToNext())if(name.equals(cur.getString(1)))return DocumentsContract.buildDocumentUriUsingTree(tree,cur.getString(0));
        }catch(SecurityException e){throw new IOException("Folder permission expired. Choose the folder again.",e);}
        return null;
    }
    public static String createFolder(Context c,String treeValue,String name)throws IOException {
        String safe=ChapterArchive.safeName(name);Uri tree=Uri.parse(treeValue);Uri folder=directory(c,tree,root(tree),safe);
        return folder.toString();
    }
    private static Uri directory(Context c,Uri tree,Uri parent,String name)throws IOException {
        Uri found=child(c,tree,parent,name);
        if(found!=null){if(!DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getContentResolver().getType(found)))throw new IOException("A file already uses folder name "+name);return found;}
        Uri result=DocumentsContract.createDocument(c.getContentResolver(),parent,DocumentsContract.Document.MIME_TYPE_DIR,name);
        if(result==null)throw new IOException("Cannot create folder "+name);
        return result;
    }
    public static String commit(Context c,String tree,String title,String chapter,File archive)throws IOException{return commit(c,tree,"Legacy",title,chapter,archive);}
    public static String commit(Context c,String treeValue,String source,String title,String chapter,File archive)throws IOException {
        String sourceName=ChapterArchive.safeName(source),book=ChapterArchive.safeName(title),ch=ChapterArchive.safeName(chapter);
        if(treeValue==null||treeValue.isEmpty()){
            File folder=new File(new File(defaultRoot(c),sourceName),book);if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("Cannot create source/manga folder.");
            if(folder.getUsableSpace()<archive.length()+1024*1024)throw new IOException("Not enough free storage for this chapter.");
            File dst=new File(folder,ChapterArchive.fileName(ch));if(dst.exists()){
                if(equal(new FileInputStream(dst),new FileInputStream(archive)))return Uri.fromFile(dst).toString();
                throw new IOException("A different archive already exists with this chapter name. It was not overwritten.");
            }
            File part=new File(folder,ChapterArchive.fileName(ch)+".part");try{copy(new FileInputStream(archive),new FileOutputStream(part));if(!part.renameTo(dst))throw new IOException("Cannot finish chapter archive.");}finally{part.delete();}
            return Uri.fromFile(dst).toString();
        }
        try{
            Uri tree=Uri.parse(treeValue),sourceDir=directory(c,tree,root(tree),sourceName),bookDir=directory(c,tree,sourceDir,book);
            Uri existing=child(c,tree,bookDir,ChapterArchive.fileName(ch));if(existing!=null){
                if(equal(open(c,existing.toString()),new FileInputStream(archive)))return existing.toString();
                throw new IOException("A different archive already exists with this chapter name. It was not overwritten.");
            }
            Uri part=DocumentsContract.createDocument(c.getContentResolver(),bookDir,ChapterArchive.MIME_TYPE,ChapterArchive.fileName(ch)+".part");if(part==null)throw new IOException("Cannot create chapter archive.");
            try{OutputStream out=c.getContentResolver().openOutputStream(part,"wt");if(out==null)throw new IOException("Cannot write chapter archive.");copy(new FileInputStream(archive),out);
                Uri result=DocumentsContract.renameDocument(c.getContentResolver(),part,ChapterArchive.fileName(ch));if(result==null)throw new IOException("Folder does not support safe archive renaming. Choose another folder.");return result.toString();
            }catch(Exception e){try{DocumentsContract.deleteDocument(c.getContentResolver(),part);}catch(Exception ignored){}if(e instanceof IOException)throw (IOException)e;throw new IOException("Cannot save archive. Check folder access and free space.",e);}
        }catch(SecurityException e){throw new IOException("Folder permission expired. Choose the download folder again.",e);}
    }
    private static boolean equal(InputStream a,InputStream b)throws IOException{
        // ZIP metadata timestamps may differ after a crash. Compare verified named page contents instead.
        try(java.util.zip.ZipInputStream x=new java.util.zip.ZipInputStream(new BufferedInputStream(a));java.util.zip.ZipInputStream y=new java.util.zip.ZipInputStream(new BufferedInputStream(b))){
            java.util.zip.ZipEntry left,right;byte[] xb=new byte[32768],yb=new byte[32768];int entries=0;
            while((left=x.getNextEntry())!=null){right=y.getNextEntry();if(right==null||!left.getName().equals(right.getName()))return false;
                int n;while((n=x.read(xb))!=-1){int off=0;while(off<n){int count=y.read(yb,off,n-off);if(count<0)return false;off+=count;}for(int i=0;i<n;i++)if(xb[i]!=yb[i])return false;}
                if(y.read()!=-1)return false;x.closeEntry();y.closeEntry();entries++;
            }
            return entries>0&&y.getNextEntry()==null;
        }
    }
    public static long available(Context c,String tree){try{return tree==null||tree.isEmpty()?defaultRoot(c).getUsableSpace():-1;}catch(Exception e){return -1;}}
    public static String existing(Context c,String treeValue,String source,String title,String chapter)throws IOException{
        String sourceName=ChapterArchive.safeName(source),manga=ChapterArchive.safeName(title),name=ChapterArchive.fileName(chapter),legacy=ChapterArchive.safeName(chapter)+".zip";
        if(treeValue==null||treeValue.isEmpty()){File folder=new File(new File(defaultRoot(c),sourceName),manga),file=new File(folder,name);if(!file.isFile())file=new File(folder,legacy);return file.isFile()?Uri.fromFile(file).toString():null;}
        try{Uri tree=Uri.parse(treeValue),src=child(c,tree,root(tree),sourceName);if(src==null)return null;Uri book=child(c,tree,src,manga);if(book==null)return null;Uri archive=child(c,tree,book,name);if(archive==null)archive=child(c,tree,book,legacy);return archive==null?null:archive.toString();}
        catch(SecurityException e){throw new IOException("Folder permission expired. Choose the download folder again.",e);}
    }
    public static void copy(InputStream input,OutputStream output)throws IOException {
        try(InputStream in=input;OutputStream out=output){byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}
    }
    public static InputStream open(Context c,String output)throws IOException {
        Uri u=Uri.parse(output);
        if("file".equals(u.getScheme()))return new FileInputStream(new File(u.getPath()));
        InputStream in=c.getContentResolver().openInputStream(u);
        if(in==null)throw new IOException("Chapter archive is unavailable");return in;
    }
    public static void delete(Context c,String output)throws IOException {
        if(output==null || output.isEmpty())return;
        Uri u=Uri.parse(output);
        if("file".equals(u.getScheme())){File f=new File(u.getPath());if(f.exists() && !f.delete())throw new IOException("Cannot delete archive");}
        else if(!DocumentsContract.deleteDocument(c.getContentResolver(),u))throw new IOException("Cannot delete archive");
    }
}
