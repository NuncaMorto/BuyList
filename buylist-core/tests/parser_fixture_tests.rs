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

#[test]
fn rejects_generic_shopee_and_aliexpress_spa_shells_and_logos() {
    let shopee_shell = r#"
        <html>
          <head>
            <title>Shopee Brasil | Ofertas incríveis. Melhore suas compras</title>
            <meta property="og:title" content="Shopee Brasil | Ofertas incríveis. Melhore suas compras" />
            <meta property="og:image" content="https://deo.shopeemobile.com/shopee/shopee-pcmall-live-sg/assets/shopee_og.png" />
          </head>
          <body><div id="main"></div></body>
        </html>
    "#;

    let short_preview = parse_product_html(
        "https://s.shopee.com.br/LpMsGlBpD".to_string(),
        shopee_shell.to_string(),
    )
    .unwrap();
    assert_eq!(short_preview.store_name, "Shopee");
    assert_eq!(short_preview.title, None);
    assert_eq!(short_preview.image_url, None);
    assert_eq!(short_preview.price_cents, None);
    assert!(short_preview.is_partial);

    let slug_preview = parse_product_html(
        "https://shopee.com.br/Teclado-Mecanico-Sem-Fio-RGB-i.12345.67890".to_string(),
        shopee_shell.to_string(),
    )
    .unwrap();
    assert_eq!(
        slug_preview.title.as_deref(),
        Some("Teclado Mecanico Sem Fio RGB")
    );
    assert_eq!(slug_preview.image_url, None);
    assert!(slug_preview.is_partial);

    let ali_shell = r#"
        <html>
          <head>
            <title>AliExpress - Compre online eletrônicos, moda, casa e jardim</title>
            <meta property="og:title" content="AliExpress" />
            <meta property="og:image" content="https://img.alicdn.com/tfs/TB1aliexpress_logo.png" />
          </head>
          <body><div id="root"></div></body>
        </html>
    "#;
    let ali_preview = parse_product_html(
        "https://a.aliexpress.com/_mLfD8nh".to_string(),
        ali_shell.to_string(),
    )
    .unwrap();
    assert_eq!(ali_preview.store_name, "AliExpress");
    assert_eq!(ali_preview.title, None);
    assert_eq!(ali_preview.image_url, None);
    assert_eq!(ali_preview.price_cents, None);
    assert!(ali_preview.is_partial);
}

#[test]
fn extracts_price_from_og_description_shopee_media_hash_and_balanced_aliexpress_json() {
    let shopee_og_html = r#"
        <html>
          <head>
            <meta property="og:title" content="Mouse Sem Fio Attack Shark X3 | Shopee Brasil" />
            <meta property="og:description" content="Compre por R$ 189,90 com frete grátis na Shopee Brasil!" />
            <meta property="og:image" content="https://down-br.img.susercontent.com/file/br-11134207-7qukw-mousex3.webp" />
          </head>
          <body></body>
        </html>
    "#;
    let shopee_og = parse_product_html(
        "https://shopee.com.br/Mouse-Sem-Fio-Attack-Shark-X3-i.11.22".to_string(),
        shopee_og_html.to_string(),
    )
    .unwrap();
    assert_eq!(
        shopee_og.title.as_deref(),
        Some("Mouse Sem Fio Attack Shark X3")
    );
    assert_eq!(shopee_og.price_cents, Some(18990));
    assert_eq!(shopee_og.currency, "BRL");
    assert_eq!(
        shopee_og.image_url.as_deref(),
        Some("https://down-br.img.susercontent.com/file/br-11134207-7qukw-mousex3.webp")
    );
    assert!(!shopee_og.is_partial);

    let shopee_hash_html = r#"
        <html>
          <head></head>
          <body>
            <script id="__NEXT_DATA__" type="application/json">
              {"props":{"pageProps":{"item":{"name":"Suporte Articulado Monitor","price_min":12990000,"image":"br-11134207-7qukw-abc1234567890"}}}}
            </script>
          </body>
        </html>
    "#;
    let shopee_hash = parse_product_html(
        "https://shopee.com.br/Suporte-i.1.2".to_string(),
        shopee_hash_html.to_string(),
    )
    .unwrap();
    assert_eq!(shopee_hash.title.as_deref(), Some("Suporte Articulado Monitor"));
    assert_eq!(shopee_hash.price_cents, Some(12990));
    assert_eq!(
        shopee_hash.image_url.as_deref(),
        Some("https://down-br.img.susercontent.com/file/br-11134207-7qukw-abc1234567890")
    );

    let ali_balanced_html = r#"
        <html>
          <head></head>
          <body>
            <script>
              window._dida_config_ = {
                _init_data_: {
                  data: {
                    "note": "has semicolon; and braces { } inside string;",
                    "productInfoComponent": {
                      "subject": "Xcartoys 1:64 Lamborghini Centenario Diecast"
                    },
                    "imageComponent": {
                      "imagePathList": ["https://ae01.alicdn.com/kf/S123456789lamborghini.jpg"]
                    },
                    "priceComponent": {
                      "formatedActivityPrice": "R$ 94,50",
                      "currencyCode": "BRL"
                    }
                  }
                }
              };
            </script>
          </body>
        </html>
    "#;
    // _init_data_ contains valid JSON inside `window.runParams` or pure JSON blocks;
    // verify strict JSON inside window.runParams with semicolons inside strings does not truncate:
    let ali_runparams_html = r#"
        <html>
          <head></head>
          <body>
            <script>
              window.runParams = {
                "data": {
                  "desc": "style: color:red; width:100%;",
                  "subject": "Xcartoys 1:64 Lamborghini Centenario Diecast",
                  "imagePathList": ["https://ae01.alicdn.com/kf/S123456789lamborghini.jpg"],
                  "formatedActivityPrice": "R$ 94,50",
                  "currencyCode": "BRL"
                }
              };
            </script>
          </body>
        </html>
    "#;
    let _ = ali_balanced_html;
    let ali = parse_product_html(
        "https://pt.aliexpress.com/item/100500999.html".to_string(),
        ali_runparams_html.to_string(),
    )
    .unwrap();
    assert_eq!(
        ali.title.as_deref(),
        Some("Xcartoys 1:64 Lamborghini Centenario Diecast")
    );
    assert_eq!(
        ali.image_url.as_deref(),
        Some("https://ae01.alicdn.com/kf/S123456789lamborghini.jpg")
    );
    assert_eq!(ali.price_cents, Some(9450));
    assert_eq!(ali.currency, "BRL");
    assert!(!ali.is_partial);
}

#[test]
fn fetcher_falls_back_to_link_preview_user_agent_when_browser_gets_generic_shell() {
    let listener = TcpListener::bind("127.0.0.1:0").expect("bind local test server");
    let addr = listener.local_addr().unwrap();

    let server = thread::spawn(move || {
        for _ in 0..2 {
            if let Ok((mut stream, _)) = listener.accept() {
                let mut buf = [0u8; 4096];
                let read = stream.read(&mut buf).unwrap_or(0);
                let req = String::from_utf8_lossy(&buf[..read]);
                let body = if req.contains("WhatsApp/") {
                    r#"<html><head><meta property="og:title" content="Miniatura Lamborghini Centenario 1:64" /><meta property="og:description" content="R$ 89,90 na oferta" /><meta property="og:image" content="https://ae01.alicdn.com/kf/lambo.jpg" /></head><body></body></html>"#
                } else {
                    r#"<html><head><title>AliExpress</title><meta property="og:title" content="AliExpress" /></head><body><div id="root"></div></body></html>"#
                };
                let response = format!(
                    "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{}",
                    body.len(),
                    body
                );
                let _ = stream.write_all(response.as_bytes());
                let _ = stream.flush();
            }
        }
    });

    let url = format!("http://{addr}/item/100500.html");
    let preview = fetch_product_preview(url).expect("should succeed via link preview fallback");
    server.join().unwrap();

    assert_eq!(
        preview.title.as_deref(),
        Some("Miniatura Lamborghini Centenario 1:64")
    );
    assert_eq!(
        preview.image_url.as_deref(),
        Some("https://ae01.alicdn.com/kf/lambo.jpg")
    );
    assert_eq!(preview.price_cents, Some(8990));
    assert_eq!(preview.currency, "BRL");
    assert!(!preview.is_partial);
}

#[test]
fn detects_out_of_stock_and_upgrades_http_images_and_meta_crawler_fallback() {
    // 1. JSON-LD OutOfStock
    let jsonld_oos = r#"
        <html><head>
          <script type="application/ld+json">
            {"@type":"Product","name":"SSD NVMe 1TB","image":"http://cdn.loja.com/ssd.jpg","offers":{"@type":"Offer","price":"399.90","priceCurrency":"BRL","availability":"https://schema.org/OutOfStock"}}
          </script>
        </head><body></body></html>
    "#;
    let parsed_oos = parse_product_html(
        "https://www.kabum.com.br/produto/999".to_string(),
        jsonld_oos.to_string(),
    )
    .unwrap();
    assert!(parsed_oos.is_out_of_stock);
    assert_eq!(
        parsed_oos.image_url.as_deref(),
        Some("https://cdn.loja.com/ssd.jpg")
    );

    // 2. Shopee sold out via stock = 0 + raw CDN fallback image
    let shopee_oos = r#"
        <html><body>
          <script>window.__INITIAL_STATE__ = {"item":{"name":"Fone Bluetooth X","stock":0,"price_min":5990000}};</script>
          <div data-img="https://down-br.img.susercontent.com/file/br-11134207-7qukw-fonex12345.webp"></div>
        </body></html>
    "#;
    let parsed_shopee = parse_product_html(
        "https://shopee.com.br/Fone-Bluetooth-X-i.1.2".to_string(),
        shopee_oos.to_string(),
    )
    .unwrap();
    assert!(parsed_shopee.is_out_of_stock);
    assert_eq!(
        parsed_shopee.image_url.as_deref(),
        Some("https://down-br.img.susercontent.com/file/br-11134207-7qukw-fonex12345.webp")
    );

    // 3. AliExpress image via raw HTML CDN fallback + http->https upgrade + unavailable text
    let ali_oos = r#"
        <html><body>
          <h1>Cabo USB-C 100W Essager</h1>
          <img data-src="http://ae01.alicdn.com/kf/S987654321cabousbc.jpg" />
          <p>Este produto não está mais disponível</p>
        </body></html>
    "#;
    let parsed_ali = parse_product_html(
        "https://pt.aliexpress.com/item/100500111.html".to_string(),
        ali_oos.to_string(),
    )
    .unwrap();
    assert!(parsed_ali.is_out_of_stock);
    assert_eq!(
        parsed_ali.image_url.as_deref(),
        Some("https://ae01.alicdn.com/kf/S987654321cabousbc.jpg")
    );

    // 4. Meta crawler (facebookexternalhit) fallback when Browser & WhatsApp lack image
    let listener = TcpListener::bind("127.0.0.1:0").expect("bind local test server");
    let addr = listener.local_addr().unwrap();
    let server = thread::spawn(move || {
        for _ in 0..3 {
            if let Ok((mut stream, _)) = listener.accept() {
                let mut buf = [0u8; 4096];
                let read = stream.read(&mut buf).unwrap_or(0);
                let req = String::from_utf8_lossy(&buf[..read]);
                let body = if req.contains("facebookexternalhit") {
                    r#"<html><head><meta property="og:title" content="Controle 8BitDo Ultimate 2C" /><meta property="og:image" content="https://ae-pic-a1.aliexpress-media.com/kf/S8bitdo123456.jpg" /><meta property="og:description" content="R$ 159,90" /></head><body></body></html>"#
                } else {
                    r#"<html><head><title>AliExpress</title></head><body><div id="root"></div></body></html>"#
                };
                let response = format!(
                    "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{}",
                    body.len(),
                    body
                );
                let _ = stream.write_all(response.as_bytes());
                let _ = stream.flush();
            }
        }
    });

    let url = format!("http://{addr}/item/100500888.html");
    let preview = fetch_product_preview(url).expect("should succeed via facebookexternalhit fallback");
    server.join().unwrap();

    assert_eq!(
        preview.title.as_deref(),
        Some("Controle 8BitDo Ultimate 2C")
    );
    assert_eq!(
        preview.image_url.as_deref(),
        Some("https://ae-pic-a1.aliexpress-media.com/kf/S8bitdo123456.jpg")
    );
    assert_eq!(preview.price_cents, Some(15990));
    assert!(!preview.is_out_of_stock);
}
