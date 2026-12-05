package com.vocasmart.search;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.vocasmart.vocabulary.Word;

/**
 * Tìm từ vựng của {@code userId} và nội dung ngữ pháp nhìn thấy được (12 thì + cấu trúc cá nhân), không phân biệt
 * hoa thường và dấu bằng {@code public.immutable_unaccent}, xếp khớp đầu chuỗi trước rồi theo độ tương đồng trigram
 * (kiến trúc mục 5.6). Mọi truy vấn lọc dữ liệu người dùng bằng {@code userId}.
 */
interface SearchRepository extends Repository<Word, UUID> {

	@Query(nativeQuery = true, value = """
			with candidates as (
			    select 'WORD' as type, w.id as id, w.term as title, w.meaning_text as subtitle,
			           w.category_id as category_id,
			           case
			               when public.immutable_unaccent(lower(w.term)) like public.immutable_unaccent(cast(:prefix as text)) escape '\\'
			                 or public.immutable_unaccent(lower(w.meaning_text)) like public.immutable_unaccent(cast(:prefix as text)) escape '\\'
			               then 0 else 1
			           end as prefix_rank,
			           greatest(
			               extensions.similarity(public.immutable_unaccent(lower(w.term)),
			                                     public.immutable_unaccent(lower(cast(:query as text)))),
			               extensions.similarity(public.immutable_unaccent(lower(w.meaning_text)),
			                                     public.immutable_unaccent(lower(cast(:query as text))))
			           ) as score
			    from word w
			    where w.user_id = :userId
			      and (public.immutable_unaccent(lower(w.term)) like public.immutable_unaccent(cast(:contains as text)) escape '\\'
			           or public.immutable_unaccent(lower(w.meaning_text)) like public.immutable_unaccent(cast(:contains as text)) escape '\\')
			    union all
			    select case when t.kind = 'TENSE' then 'TENSE' else 'STRUCTURE' end as type,
			           t.id as id,
			           coalesce(t.title_en, t.title_vi) as title,
			           case
			               when t.title_en is not null then t.title_vi
			               when t.kind = 'TENSE' then 'Thì tiếng Anh'
			               else 'Cấu trúc ngữ pháp'
			           end as subtitle,
			           cast(null as uuid) as category_id,
			           case
			               when public.immutable_unaccent(lower(t.title_vi)) like public.immutable_unaccent(cast(:prefix as text)) escape '\\'
			                 or public.immutable_unaccent(lower(coalesce(t.title_en, ''))) like public.immutable_unaccent(cast(:prefix as text)) escape '\\'
			               then 0 else 1
			           end as prefix_rank,
			           greatest(
			               extensions.similarity(public.immutable_unaccent(lower(t.title_vi)),
			                                     public.immutable_unaccent(lower(cast(:query as text)))),
			               extensions.similarity(public.immutable_unaccent(lower(coalesce(t.title_en, ''))),
			                                     public.immutable_unaccent(lower(cast(:query as text)))),
			               extensions.similarity(public.immutable_unaccent(lower(t.formula)),
			                                     public.immutable_unaccent(lower(cast(:query as text)))),
			               extensions.similarity(public.immutable_unaccent(lower(t.description)),
			                                     public.immutable_unaccent(lower(cast(:query as text))))
			           ) as score
			    from grammar_topic t
			    where (t.kind = 'TENSE' or (t.kind = 'CUSTOM' and t.owner_user_id = :userId))
			      and (public.immutable_unaccent(lower(t.title_vi)) like public.immutable_unaccent(cast(:contains as text)) escape '\\'
			           or public.immutable_unaccent(lower(coalesce(t.title_en, ''))) like public.immutable_unaccent(cast(:contains as text)) escape '\\'
			           or public.immutable_unaccent(lower(t.formula)) like public.immutable_unaccent(cast(:contains as text)) escape '\\'
			           or public.immutable_unaccent(lower(t.description)) like public.immutable_unaccent(cast(:contains as text)) escape '\\')
			)
			select type, id, title, subtitle, category_id as "categoryId"
			from candidates
			order by prefix_rank, score desc, lower(title), id
			limit 10
			""")
	List<SearchRow> search(@Param("userId") UUID userId, @Param("query") String query,
			@Param("prefix") String prefix, @Param("contains") String contains);

	interface SearchRow {

		String getType();

		UUID getId();

		String getTitle();

		String getSubtitle();

		UUID getCategoryId();

	}

}
