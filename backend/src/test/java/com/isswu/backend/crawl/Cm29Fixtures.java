package com.isswu.backend.crawl;

/** 29CM 응답의 구조만 본뜬 가짜 데이터. 실제 상품 글이나 리뷰는 담지 않음. */
public final class Cm29Fixtures {

    private Cm29Fixtures() {
    }

    public static String page(String name) {
        return """
                <!DOCTYPE html><html><head>
                <meta property="og:image" content="https://example.com/img.jpg"/>
                <script type="application/ld+json">{"@type":"BreadcrumbList"}</script>
                <script type="application/ld+json">{"@type":"Product","name":"%s","brand":{"name":"브랜드"},"category":"니트"}</script>
                </head><body><main>
                <div><h2>상품설명</h2><div><div><p>DETAIL</p><p>Wool 30%%<br>Acrylic 70%%</p></div>
                <div>- 허리 전체를 밴딩 처리해
                편안함</div></div></div>
                <div><h2>상품정보</h2><div><table><tbody>
                <tr><th>제품 소재</th><td>상세 페이지 참고</td></tr>
                <tr><th>색상</th><td>Grey</td></tr>
                </tbody></table></div></div>
                <div><h2>판매자정보</h2><p>사업장 소재지</p></div>
                </main></body></html>
                """.formatted(name);
    }

    public static String reviews(String... contents) {
        StringBuilder results = new StringBuilder();
        for (String content : contents) {
            if (!results.isEmpty()) {
                results.append(',');
            }
            results.append("{\"userId\":\"abc*****\",\"userNo\":1234567,\"userSize\":[\"165cm\",\"46kg\"],")
                    .append("\"contents\":\"").append(content).append("\"}");
        }
        return "{\"result\":\"SUCCESS\",\"data\":{\"count\":" + contents.length + ",\"results\":[" + results + "]}}";
    }
}
