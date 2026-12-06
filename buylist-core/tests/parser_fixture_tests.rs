use std::io::{Read, Write};
use std::net::TcpListener;
use std::thread;

use buylist_core::{fetch_product_preview, parse_product_html, CoreError};

fn fixture(name: &str) -> String {
    let path = format!("{}/tests/fixtures/{name}", env!("CARGO_MANIFEST_DIR"));
    std::fs::read_to_string(&path).unwrap_or_else(|e| panic!("failed to read {path}: {e}"))
}

#[test]
fn parses_jsonld_graph_aggregate_offer_and_relative_image() {
    let html = fixture("jsonld_product.html");
    let preview =
        parse_product_html("https://www.kabum.com.br/produto/123".to_string(), html).unwrap();

    assert_eq!(preview.store_name, "kabum.com.br");
    assert_eq!(preview.store_key, "generic");
    assert_eq!(
        preview.title.as_deref(),
        Some("Cafeteira Expresso & Cappuccino 15 Bar")
    );
    assert_eq!(
        preview.image_url.as_deref(),
        Some("https://www.kabum.com.br/fotos/cafeteira-15bar.jpg")
    );
    assert_eq!(preview.price_cents, Some(64990));
    assert_eq!(preview.currency, "BRL");
    assert_eq!(preview.extraction_source, "json_ld");
    assert!(!preview.is_partial);
}

#[test]
fn parses_open_graph_metadata() {
    let html = fixture("open_graph.html");
    let preview =
        parse_product_html("https://www.kabum.com.br/produto/456".to_string(), html).unwrap();

    assert_eq!(
        preview.title.as_deref(),
        Some("Teclado Mecânico Keychron K2 - KaBuM")
    );
    assert_eq!(
        preview.image_url.as_deref(),
        Some("https://cdn.example.com/keychron-k2.webp")
    );
    assert_eq!(preview.price_cents, Some(58990));
    assert_eq!(preview.currency, "BRL");
    assert_eq!(preview.extraction_source, "open_graph");
    assert!(!preview.is_partial);
}

#[test]
fn parses_all_12_priority_store_fixtures() {
    let cases = [
        (
            "amazon_br.html",
            "https://www.amazon.com.br/dp/B09V3KXJPB?utm_source=wa",
            "Amazon",
            "amazon_br",
            "Kindle 11ª Geração 16GB - Preto",
            "https://m.media-amazon.com/images/I/71kindle._AC_SL1500_.jpg",
            49900,
            "BRL",
        ),
        (
            "mercado_livre.html",
            "https://produto.mercadolivre.com.br/MLB-12345?matt_tool=1",
            "Mercado Livre",
            "mercado_livre",
            "Fone Bluetooth JBL Tune 520BT Preto",
            "https://http2.mlstatic.com/D_NQ_NP_2X_jbl520bt.webp",
            23990,
            "BRL",
        ),
        (
            "shopee.html",
            "https://shopee.com.br/garrafa-termica-i.1.2?sp_atk=abc",
            "Shopee",
            "shopee",
            "Garrafa Térmica Inox 750ml Parede Dupla",
            "https://down-br.img.susercontent.com/file/garrafa-inox.jpg",
            8990,
            "BRL",
        ),
        (
            "aliexpress.html",
            "https://pt.aliexpress.com/item/100500.html?spm=123",
            "AliExpress",
            "aliexpress",
            "Ugreen USB-C Hub 8 in 1 4K HDMI 100W PD",
            "https://ae01.alicdn.com/kf/ugreen-hub.jpg",
            2999,
            "USD",
        ),
        (
            "drogaria_araujo.html",
            "https://www.araujo.com.br/protetor-solar/p",
            "Drogaria Araujo",
            "drogaria_araujo",
            "Protetor Solar La Roche-Posay Anthelios Airlicium FPS 60 50g",
            "https://araujo.vteximg.com.br/arquivos/ids/12345/anthelios.jpg",
            8990,
            "BRL",
        ),
        (
            "cea.html",
            "https://www.cea.com.br/jaqueta-jeans/p",
            "C&A",
            "cea",
            "Jaqueta Jeans Masculina Azul Médio",
            "https://cea.vtexassets.com/arquivos/ids/998877/jaqueta-jeans.jpg",
            17990,
            "BRL",
        ),
        (
            "renner.html",
            "https://www.lojasrenner.com.br/p/camiseta-pima",
            "Renner",
            "renner",
            "Camiseta Básica Algodão Pima Branca",
            "https://www.lojasrenner.com.br/img/produtos/camiseta-pima.jpg",
            7990,
            "BRL",
        ),
        (
            "riachuelo.html",
            "https://www.riachuelo.com.br/calca-chino",
            "Riachuelo",
            "riachuelo",
            "Calça Chino Masculina Bege",
            "https://static.riachuelo.com.br/RCHLO/calca-chino.jpg",
            15990,
            "BRL",
        ),
        (
            "nike.html",
            "https://www.nike.com.br/tenis-air-force-1",
            "Nike",
            "nike",
            "Tênis Nike Air Force 1 '07 Masculino",
            "https://imgnike-a.akamaihd.net/768x768/air-force-1.jpg",
            79999,
            "BRL",
        ),
        (
            "adidas.html",
            "https://www.adidas.com.br/tenis-ultraboost-light",
            "Adidas",
            "adidas",
            "Tênis Ultraboost Light Corrida",
            "https://assets.adidas.com/images/ultraboost-light.jpg",
            89990,
            "BRL",
        ),
        (
            "terabyteshop.html",
            "https://www.terabyteshop.com.br/produto/24567/ryzen-7800x3d",
            "TerabyteShop",
            "terabyteshop",
            "Processador AMD Ryzen 7 7800X3D 4.2GHz AM5",
            "https://img.terabyteshop.com.br/produto/g/ryzen-7800x3d.jpg",
            249990,
            "BRL",
        ),
        (
            "pichau.html",
            "https://www.pichau.com.br/placa-de-video-rtx-4070-super",
            "Pichau",
            "pichau",
            "Placa de Vídeo Gigabyte GeForce RTX 4070 Super 12GB",
            "https://media.pichau.com.br/media/catalog/product/rtx4070super.jpg",
            389990,
            "BRL",
        ),
    ];

    for (
        file,
        url,
        expected_store,
        expected_key,
        expected_title,
        expected_image,
        expected_price,
        expected_currency,
    ) in cases
    {
        let html = fixture(file);
        let preview = parse_product_html(url.to_string(), html)
            .unwrap_or_else(|e| panic!("failed parsing {file}: {e}"));

        assert_eq!(preview.store_name, expected_store, "{file}: store_name");
        assert_eq!(preview.store_key, expected_key, "{file}: store_key");
        assert_eq!(preview.title.as_deref(), Some(expected_title), "{file}: title");
        assert_eq!(
            preview.image_url.as_deref(),
            Some(expected_image),
            "{file}: image_url"
        );
        assert_eq!(preview.price_cents, Some(expected_price), "{file}: price_cents");
        assert_eq!(preview.currency, expected_currency, "{file}: currency");
        assert_eq!(preview.extraction_source, "store_adapter", "{file}: source");
        assert!(!preview.is_partial, "{file}: should not be partial");
    }
}

#[test]
fn falls_back_to_heuristic_and_url_only_cleanly() {
    let html = fixture("heuristic_only.html");
    let preview =
        parse_product_html("https://lojalocal.com.br/mochila".to_string(), html).unwrap();
    assert_eq!(
        preview.title.as_deref(),
        Some("Mochila Impermeável 30L Preta")
    );
    assert_eq!(preview.price_cents, Some(24990));
    assert_eq!(preview.currency, "BRL");
    assert_eq!(preview.extraction_source, "heuristic");
    assert!(!preview.is_partial);

    let empty_preview = parse_product_html(
        "https://www.amazon.com.br/dp/B09?tag=abc".to_string(),
        String::new(),
    )
    .unwrap();
    assert_eq!(
        empty_preview.normalized_url,
        "https://www.amazon.com.br/dp/B09"
    );
    assert_eq!(empty_preview.extraction_source, "url_only");
    assert!(empty_preview.is_partial);

    let antibot_html = "<html><head><title>Just a moment...</title></head><body>Cloudflare</body></html>";
    let antibot = parse_product_html(
        "https://www.amazon.com.br/dp/B09".to_string(),
        antibot_html.to_string(),
    )
    .unwrap();
    assert_eq!(antibot.title, None);
    assert_eq!(antibot.extraction_source, "url_only");
    assert!(antibot.is_partial);
}

#[test]
fn fetcher_rejects_invalid_url_and_degrades_gracefully_on_http_403() {
    let invalid = fetch_product_preview("not a valid url".to_string()).unwrap_err();
    assert!(matches!(invalid, CoreError::InvalidUrl { .. }));

    let listener = TcpListener::bind("127.0.0.1:0").expect("bind local test server");
    let addr = listener.local_addr().unwrap();

    let server = thread::spawn(move || {
        if let Ok((mut stream, _)) = listener.accept() {
            let mut buf = [0u8; 1024];
            let _ = stream.read(&mut buf);
            let response = "HTTP/1.1 403 Forbidden\r\nContent-Length: 9\r\nConnection: close\r\n\r\nForbidden";
            let _ = stream.write_all(response.as_bytes());
            let _ = stream.flush();
        }
    });

    let url = format!("http://{addr}/produto/123?utm_source=test");
    let preview = fetch_product_preview(url).expect("403 should degrade gracefully");
    server.join().unwrap();

    assert_eq!(preview.normalized_url, format!("http://{addr}/produto/123"));
    assert_eq!(preview.extraction_source, "url_only");
    assert!(preview.is_partial);
    assert_eq!(preview.title, None);
    assert_eq!(preview.price_cents, None);
    assert_eq!(preview.currency, "BRL");
}
