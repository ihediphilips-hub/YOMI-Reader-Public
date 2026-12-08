package com.kage.reader.core;
import com.android.apksig.ApkVerifier;
import java.io.*;
import java.security.MessageDigest;
import java.util.Locale;
/** APK integrity plus repository signer; independent of Android for recorded tests. */
public final class ExtensionSignature {
 private ExtensionSignature(){}
 public static void verify(File apk,String expected)throws Exception {
  // API-1.6 APKs require Android 26 and use v2/v3; checking 23 incorrectly demands v1.
  ApkVerifier.Result verified=new ApkVerifier.Builder(apk).setMinCheckedPlatformVersion(26).build().verify();
  if(!verified.isVerified())throw new IOException("APK signature verification failed");
  if(expected==null||!expected.matches("[a-fA-F0-9]{64}"))throw new IOException("Invalid repository signing key");
  if(verified.getSignerCertificates().size()!=1)throw new IOException("Extension must have exactly one signing certificate");
  StringBuilder hex=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(verified.getSignerCertificates().get(0).getEncoded()))hex.append(String.format(Locale.ROOT,"%02x",b));
  if(!hex.toString().equalsIgnoreCase(expected))throw new IOException("Extension signing certificate does not match its repository");
 }
}
