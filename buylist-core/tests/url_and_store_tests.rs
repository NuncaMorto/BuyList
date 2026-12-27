use buylist_core::stores::detect_store;
use buylist_core::{
    detect_store_name, extract_url_from_shared_text, normalize_product_url, CoreError,
};

#[test]
fn extracts_url_from_messy_share_sheet_text() {
    let shared = "Confira este produto na Amazon! https://a.co/d/abc?utm_source=wa.";
    assert_eq!(
        extract_url_from_shared_text(shared.to_string()),
        Some("https://a.co/d/abc?utm_source=wa".to_string())
    );

    let wrapped = "Olha isso (https://meli.la/1xyz23)!";
    assert_eq!(
        extract_url_from_shared_text(wrapped.to_string()),
        Some("https://meli.la/1xyz23".to_string())
    );

    let balanced_parens = "Veja https://example.com/item_(novo), muito bom!";
    assert_eq!(
        extract_url_from_shared_text(balanced_parens.to_string()),
        Some("https://example.com/item_(novo)".to_string())
    );

    assert_eq!(
        extract_url_from_shared_text("Apenas texto sem link".to_string()),
        None
    );
}

#[test]
fn normalizes_url_stripping_tracking_and_fragment_while_keeping_product_params() {
    let raw = "Olha esse produto: https://www.amazon.com.br/dp/B09V3KXJPB?id=42&skuId=99&cor=preto&tamanho=G&variant=pro&utm_source=wa&utm_medium=share&ref=pd_sl&ref_=abc&tag=promo-20&psc=1&pf_rd_r=123&pd_rd_w=456&fbclid=xyz&gclid=789&srsltid=000&gad_source=1#reviews";
    let normalized = normalize_product_url(raw.to_string()).expect("valid url");
    assert_eq!(
        normalized,
        "https://www.amazon.com.br/dp/B09V3KXJPB?id=42&skuId=99&cor=preto&tamanho=G&variant=pro"
    );

    let ml = "https://produto.mercadolivre.com.br/MLB-12345?itemId=777&matt_tool=123&matt_word=abc&spm=1.2&scm=3.4&pvid=5&algo_pvid=6&algo_exp_id=7&aff_fcid=8&mkcid=1&mkrid=2&campid=3";
    let ml_norm = normalize_product_url(ml.to_string()).expect("valid ml url");
    assert_eq!(
        ml_norm,
        "https://produto.mercadolivre.com.br/MLB-12345?itemId=777"
    );
}

#[test]
fn rejects_invalid_or_non_http_urls() {
    for invalid in [
        "",
        "   ",
        "not a url",
        "ftp://example.com/product",
        "javascript:alert(1)",
        "file:///etc/passwd",
    ] {
        let err = normalize_product_url(invalid.to_string()).unwrap_err();
        assert!(
            matches!(err, CoreError::InvalidUrl { .. }),
            "expected InvalidUrl for {invalid:?}, got {err:?}"
        );
    }
}

#[test]
fn detects_all_12_priority_stores_and_generic_fallback() {
    let cases = [
        ("https://www.amazon.com.br/dp/B09", "Amazon", "amazon_br"),
        ("https://amzn.to/3abc123", "Amazon", "amazon_br"),
        ("https://a.co/d/xyz", "Amazon", "amazon_br"),
        (
            "https://www.mercadolivre.com.br/p/MLB123",
            "Mercado Livre",
            "mercado_livre",
        ),
        (
            "https://produto.mercadolivre.com.br/MLB-123",
            "Mercado Livre",
            "mercado_livre",
        ),
        ("https://meli.la/2abc", "Mercado Livre", "mercado_livre"),
        ("https://shopee.com.br/produto-i.1.2", "Shopee", "shopee"),
        ("https://s.shopee.com.br/LpMsGlBpD", "Shopee", "shopee"),
        ("https://br.shp.ee/abc1234", "Shopee", "shopee"),
        ("https://shp.ee/xyz987", "Shopee", "shopee"),
        (
            "https://www.aliexpress.com/item/123.html",
            "AliExpress",
            "aliexpress",
        ),
        (
            "https://pt.aliexpress.com/item/123.html",
            "AliExpress",
            "aliexpress",
        ),
        ("https://a.aliexpress.com/_mLfD8nh", "AliExpress", "aliexpress"),
        (
            "https://s.click.aliexpress.com/e/_abc",
            "AliExpress",
            "aliexpress",
        ),
        (
            "https://www.araujo.com.br/protetor-solar/p",
            "Drogaria Araujo",
            "drogaria_araujo",
        ),
        ("https://www.cea.com.br/jaqueta/p", "C&A", "cea"),
        (
            "https://www.lojasrenner.com.br/p/camiseta",
            "Renner",
            "renner",
        ),
        (
            "https://www.riachuelo.com.br/calca-chino",
            "Riachuelo",
            "riachuelo",
        ),
        ("https://www.nike.com.br/tenis-air", "Nike", "nike"),
        ("https://www.nike.com/t/air-force", "Nike", "nike"),
        ("https://www.adidas.com.br/ultraboost", "Adidas", "adidas"),
        ("https://www.adidas.com/us/ultraboost", "Adidas", "adidas"),
        (
            "https://www.terabyteshop.com.br/produto/123",
            "TerabyteShop",
            "terabyteshop",
        ),
        (
            "https://www.pichau.com.br/placa-de-video-rtx",
            "Pichau",
            "pichau",
        ),
        (
            "https://www.kabum.com.br/produto/999",
            "KaBuM!",
            "kabum",
        ),
        (
            "https://m.magazineluiza.com.br/p/123",
            "Magazine Luiza",
            "magazineluiza",
        ),
        (
            "https://www.underarmour.com.br/short/p",
            "Under Armour",
            "under_armour",
        ),
        (
            "https://www.olympikus.com.br/tenis/p",
            "Olympikus",
            "olympikus",
        ),
        (
            "https://www.mizuno.com.br/tenis/p",
            "Mizuno",
            "mizuno",
        ),
        (
            "https://www.tf.com.br/camiseta/p",
            "Track&Field",
            "track_field",
        ),
        (
            "https://www.hering.com.br/camiseta/p",
            "Hering",
            "hering",
        ),
        (
            "https://www.usereserva.com/polo/p",
            "Reserva",
            "reserva",
        ),
        (
            "https://site.fastshop.com.br/tv/p",
            "Fast Shop",
            "fast_shop",
        ),
        (
            "https://shop.samsung.com/br/galaxy/p",
            "Samsung Brasil",
            "samsung",
        ),
        (
            "https://loja.electrolux.com.br/geladeira/p",
            "Electrolux",
            "electrolux",
        ),
        (
            "https://www.drogariasaopaulo.com.br/creatina/p",
            "Drogaria São Paulo",
            "drogaria_sp",
        ),
        (
            "https://www.paguemenos.com.br/vitamina/p",
            "Pague Menos",
            "pague_menos",
        ),
        (
            "https://www.netshoes.com.br/tenis/p",
            "Netshoes",
            "netshoes",
        ),
        (
            "https://www.centauro.com.br/short/p",
            "Centauro",
            "centauro",
        ),
        (
            "https://www.casasbahia.com.br/fogao/p",
            "Casas Bahia",
            "casas_bahia",
        ),
        (
            "https://www.buscape.com.br/fone/p",
            "Buscapé",
            "buscape",
        ),
        (
            "https://www.decathlon.com.br/mochila/p",
            "Decathlon",
            "decathlon",
        ),
        (
            "https://www.lojinhaexemplo.com.br/p/123",
            "lojinhaexemplo.com.br",
            "generic",
        ),
    ];

    for (url, expected_name, expected_key) in cases {
        let info = detect_store(url);
        assert_eq!(info.name, expected_name, "store_name mismatch for {url}");
        assert_eq!(info.key, expected_key, "store_key mismatch for {url}");
        assert_eq!(detect_store_name(url.to_string()), expected_name);
    }
}
