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
    public static String commit(Context c,String treeValue,String title,String chapter,File archive)throws IOException {
        String book=ChapterArchive.safeName(title),ch=ChapterArchive.safeName(chapter);
        if(treeValue==null || treeValue.isEmpty()) {
            File chapterDir=new File(new File(defaultRoot(c),book),ch);
            if(!chapterDir.isDirectory() && !chapterDir.mkdirs())throw new IOException("Cannot create chapter folder");
            File dst=new File(chapterDir,ch+".zip"),part=new File(chapterDir,ch+".zip.part");
            try {copy(new FileInputStream(archive),new FileOutputStream(part));
                if(!part.renameTo(dst))throw new IOException("Cannot finish chapter ZIP");
            }finally{part.delete();}
            return Uri.fromFile(dst).toString();
        }
        Uri tree=Uri.parse(treeValue),bookDir=directory(c,tree,root(tree),book),chDir=directory(c,tree,bookDir,ch);
        String temporary=ch+".zip.part";
        Uri old=child(c,tree,chDir,temporary);
        if(old!=null)DocumentsContract.deleteDocument(c.getContentResolver(),old);
        Uri part=DocumentsContract.createDocument(c.getContentResolver(),chDir,"application/zip",temporary);
        if(part==null)throw new IOException("Cannot create chapter ZIP");
        try {
            OutputStream out=c.getContentResolver().openOutputStream(part,"wt");
            if(out==null)throw new IOException("Cannot write chapter ZIP");
            copy(new FileInputStream(archive),out);
            Uri existing=child(c,tree,chDir,ch+".zip");
            if(existing!=null)DocumentsContract.deleteDocument(c.getContentResolver(),existing);
            Uri result=DocumentsContract.renameDocument(c.getContentResolver(),part,ch+".zip");
            if(result==null)throw new IOException("This folder does not support renaming ZIP files. Choose another folder.");
            return result.toString();
        } catch(Exception e) {
            try{DocumentsContract.deleteDocument(c.getContentResolver(),part);}catch(Exception ignored){}
            if(e instanceof IOException)throw (IOException)e;
            throw new IOException("Cannot save ZIP. Check the chosen folder and available space.",e);
        }
    }
    public static void copy(InputStream input,OutputStream output)throws IOException {
        try(InputStream in=input;OutputStream out=output){byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}
    }
    public static InputStream open(Context c,String output)throws IOException {
        Uri u=Uri.parse(output);
        if("file".equals(u.getScheme()))return new FileInputStream(new File(u.getPath()));
        InputStream in=c.getContentResolver().openInputStream(u);
        if(in==null)throw new IOException("Chapter ZIP is unavailable");return in;
    }
    public static void delete(Context c,String output)throws IOException {
        if(output==null || output.isEmpty())return;
        Uri u=Uri.parse(output);
        if("file".equals(u.getScheme())){File f=new File(u.getPath());if(f.exists() && !f.delete())throw new IOException("Cannot delete ZIP");}
        else if(!DocumentsContract.deleteDocument(c.getContentResolver(),u))throw new IOException("Cannot delete ZIP");
    }
}
