package com.vocasmart.domain.importing;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Spec Nhập bài học: tên hằng, chữ thường và ký hiệu từ loại của sổ học (giao ước 17). */
class PartOfSpeechMapperTest {

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			NOUN          | NOUN
			noun          | NOUN
			n.            | NOUN
			n./v.         | NOUN
			v.            | VERB
			Verb          | VERB
			adj.          | ADJECTIVE
			adv.          | ADVERB
			PHRASAL_VERB  | PHRASAL_VERB
			phr. v.       | PHRASAL_VERB
			phrasal verb  | PHRASAL_VERB
			expr.         | PHRASE
			PHRASE        | PHRASE
			""")
	void mapsKnownValues(String raw, String expected) {
		assertThat(PartOfSpeechMapper.map(raw)).contains(expected);
	}

	@ParameterizedTest
	@ValueSource(strings = { "danh từ", "pron.", "", "   " })
	void unknownValuesMapToNothing(String raw) {
		assertThat(PartOfSpeechMapper.map(raw)).isEmpty();
	}

}
