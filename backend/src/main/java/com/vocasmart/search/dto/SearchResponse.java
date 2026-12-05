package com.vocasmart.search.dto;

import java.util.List;

/** Kết quả ô tìm kiếm toàn cục: tối đa 10 gợi ý, khớp đầu chuỗi trước rồi theo độ tương đồng (kiến trúc mục 5.6). */
public record SearchResponse(List<SearchItem> items) {

}
