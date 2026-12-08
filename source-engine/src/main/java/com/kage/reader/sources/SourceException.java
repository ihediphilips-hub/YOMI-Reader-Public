package com.kage.reader.sources;

/** Source failure with a kind the UI can present honestly. */
public class SourceException extends Exception {
    public enum Kind {
        NETWORK, DNS, TLS, NOT_FOUND, FORMAT, TIMEOUT, SITE_UNAVAILABLE, ACCESS_RESTRICTED, UNSUPPORTED, PARSE, CANCELLED
    }

    public final Kind kind;
    /** HTTP status code, or 0 if not applicable. */
    public final int httpCode;
    /** True if the site answered with a captcha / bot challenge. YOMI never bypasses these. */
    public final boolean captcha;

    public SourceException(Kind kind, String message, int httpCode, boolean captcha, Throwable cause) {
        super(message, cause);
        this.kind = kind;
        this.httpCode = httpCode;
        this.captcha = captcha;
    }

    public static SourceException network(String message, Throwable cause) {
        return new SourceException(Kind.NETWORK, message, 0, false, cause);
    }

    public static SourceException timeout(Throwable cause) {
        return new SourceException(Kind.TIMEOUT, "Timed out", 0, false, cause);
    }

    public static SourceException http(int code, boolean captcha) {
        Kind kind = (code == 401 || code == 403 || code == 429 || captcha)
                ? Kind.ACCESS_RESTRICTED : code == 404 ? Kind.NOT_FOUND : Kind.SITE_UNAVAILABLE;
        return new SourceException(kind, "HTTP " + code, code, captcha, null);
    }

    public static SourceException unsupported(String what) {
        return new SourceException(Kind.UNSUPPORTED, "Not supported: " + what, 0, false, null);
    }

    public static SourceException parse(String message, Throwable cause) {
        return new SourceException(Kind.PARSE, message, 0, false, cause);
    }

    public static SourceException cancelled() {
        return new SourceException(Kind.CANCELLED, "Cancelled", 0, false, null);
    }

    /** Whether trying the same request again could plausibly help. */
    public boolean isRetryable() {
        switch (kind) {
            case NETWORK:
            case TIMEOUT:
                return true;
            case SITE_UNAVAILABLE:
                return httpCode >= 500;
            default:
                return false;
        }
    }

    public static SourceException dns(Throwable e){return new SourceException(Kind.DNS,"DNS lookup failed",0,false,e);}
    public static SourceException tls(Throwable e){return new SourceException(Kind.TLS,"TLS certificate/connection failed",0,false,e);}
    public static SourceException format(String message){return new SourceException(Kind.FORMAT,message,0,false,null);}
    /** Safe diagnostics: never prints a URL, query, headers, response body or cause. */
    public String userMessage(){
        switch(kind){
            case DNS:return "Domain unavailable.";
            case TLS:return "Secure connection failed.";
            case NOT_FOUND:return "Page not found.";
            case FORMAT:return "Unsupported image format.";
            case NETWORK:return "Connection failed.";
            case TIMEOUT:return "Request timed out.";
            case ACCESS_RESTRICTED:return captcha ? "CAPTCHA required." : "Access denied.";
            case SITE_UNAVAILABLE:return "Server unavailable.";
            case PARSE:
                String reason=reasonCode();
                if("CATALOGUE_EXTRACTION".equals(reason))return "Catalogue unavailable.";
                if("DETAILS_EXTRACTION".equals(reason))return "Details unavailable.";
                if("CHAPTER_EXTRACTION".equals(reason))return "Chapters unavailable.";
                if("READING_EXTRACTION".equals(reason))return "Pages unavailable.";
                return "Source needs an update.";
            case UNSUPPORTED:
                if(getMessage()!=null && getMessage().contains("Extension runtime unavailable"))
                    return "Extension runtime unavailable. Update Yomi.";
                if(getMessage()!=null && getMessage().contains("MangaDex has no hosted English chapters"))
                    return "No English chapters are hosted here. Open the official publisher or try another source.";
                return "Not supported.";
            case CANCELLED:return "Cancelled.";
            default:return "Request failed.";
        }
    }
    /** Internal stage hints without raw exception text/URL/body/header leakage. */
    public String reasonCode(){
        if(kind!=Kind.PARSE)return kind.name();
        String m=getMessage()==null?"":getMessage().toLowerCase(java.util.Locale.ROOT);
        if(m.contains("reading") || m.contains("page image") || m.contains("reading pages"))return "READING_EXTRACTION";
        if(m.contains("chapter"))return "CHAPTER_EXTRACTION";
        if(m.contains("title") || m.contains("details"))return "DETAILS_EXTRACTION";
        if(m.contains("catalogue") || m.contains("listing"))return "CATALOGUE_EXTRACTION";
        if(m.contains("redirect") || m.contains("foreign") || m.contains("identifier"))return "SOURCE_CONFINEMENT";
        return "UNEXPECTED_STRUCTURE";
    }
    public String diagnostic(String sourceName,String operation){return sourceName+" · "+operation+" · "+kind.name()+" · "+reasonCode()+"\n"+userMessage();}

    public static SourceException wrap(Throwable t) {
        if (t instanceof SourceException) return (SourceException) t;
        return new SourceException(Kind.PARSE, String.valueOf(t.getMessage()), 0, false, t);
    }
}
