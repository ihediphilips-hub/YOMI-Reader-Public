package com.kage.reader.yomi.parsers.exception

import okio.IOException
import com.kage.reader.yomi.parsers.InternalParsersApi
import com.kage.reader.yomi.parsers.model.MangaSource

/**
 * Authorization is required for access to the requested content
 */
public class AuthRequiredException @InternalParsersApi @JvmOverloads constructor(
	public val source: MangaSource,
	cause: Throwable? = null,
) : IOException("Authorization required", cause)
