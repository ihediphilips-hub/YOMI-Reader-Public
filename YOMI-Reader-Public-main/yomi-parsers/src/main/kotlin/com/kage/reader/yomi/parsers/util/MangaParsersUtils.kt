@file:JvmName("MangaParsersUtils")

package com.kage.reader.yomi.parsers.util

import com.kage.reader.yomi.parsers.model.MangaChapter
import com.kage.reader.yomi.parsers.model.MangaListFilter
import kotlin.contracts.contract

public fun MangaListFilter?.isNullOrEmpty(): Boolean {
	contract {
		returns(false) implies (this@isNullOrEmpty != null)
	}
	return this == null || this.isEmpty()
}

public fun Collection<MangaChapter>.findById(chapterId: Long): MangaChapter? = find { x ->
	x.id == chapterId
}
