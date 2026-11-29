package com.kage.reader.yomi.parsers.exception

import okio.IOException
import org.json.JSONArray
import com.kage.reader.yomi.parsers.InternalParsersApi
import com.kage.reader.yomi.parsers.util.json.mapJSONNotNull

public class GraphQLException @InternalParsersApi constructor(errors: JSONArray) : IOException() {

	public val messages: List<String> = errors.mapJSONNotNull {
		it.getString("message")
	}

	override val message: String
		get() = messages.joinToString("\n")
}
