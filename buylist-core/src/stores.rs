use url::Url;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct StoreInfo {
    pub name: String,
    pub key: String,
}

fn host_matches(host: &str, domain: &str) -> bool {
    host == domain
        || (host.len() > domain.len()
            && host.ends_with(domain)
            && host.as_bytes()[host.len() - domain.len() - 1] == b'.')
}

fn extract_host(raw_url: &str) -> Option<String> {
    let trimmed = raw_url.trim();
    if trimmed.is_empty() {
        return None;
    }
    let parsed = Url::parse(trimmed).or_else(|_| Url::parse(&format!("https://{trimmed}"))).ok()?;
    parsed.host_str().map(|h| h.to_ascii_lowercase())
}

pub fn detect_store(raw_url: &str) -> StoreInfo {
    let Some(host) = extract_host(raw_url) else {
        return StoreInfo {
            name: "Loja".to_string(),
            key: "generic".to_string(),
        };
    };

    if host_matches(&host, "amazon.com.br")
        || host_matches(&host, "amzn.to")
        || host_matches(&host, "a.co")
    {
        return StoreInfo {
            name: "Amazon".to_string(),
            key: "amazon_br".to_string(),
        };
    }

    if host_matches(&host, "mercadolivre.com.br") || host_matches(&host, "meli.la") {
        return StoreInfo {
            name: "Mercado Livre".to_string(),
            key: "mercado_livre".to_string(),
        };
    }

    if host_matches(&host, "shopee.com.br")
        || host_matches(&host, "shopee.com")
        || host_matches(&host, "shp.ee")
    {
        return StoreInfo {
            name: "Shopee".to_string(),
            key: "shopee".to_string(),
        };
    }

    if host_matches(&host, "aliexpress.com")
        || host_matches(&host, "aliexpress.us")
        || host_matches(&host, "aliexpress.ru")
    {
        return StoreInfo {
            name: "AliExpress".to_string(),
            key: "aliexpress".to_string(),
        };
    }

    if host_matches(&host, "araujo.com.br") {
        return StoreInfo {
            name: "Drogaria Araujo".to_string(),
            key: "drogaria_araujo".to_string(),
        };
    }

    if host_matches(&host, "cea.com.br") {
        return StoreInfo {
            name: "C&A".to_string(),
            key: "cea".to_string(),
        };
    }

    if host_matches(&host, "lojasrenner.com.br") {
        return StoreInfo {
            name: "Renner".to_string(),
            key: "renner".to_string(),
        };
    }

    if host_matches(&host, "riachuelo.com.br") {
        return StoreInfo {
            name: "Riachuelo".to_string(),
            key: "riachuelo".to_string(),
        };
    }

    if host_matches(&host, "nike.com.br") || host_matches(&host, "nike.com") {
        return StoreInfo {
            name: "Nike".to_string(),
            key: "nike".to_string(),
        };
    }

    if host_matches(&host, "adidas.com.br") || host_matches(&host, "adidas.com") {
        return StoreInfo {
            name: "Adidas".to_string(),
            key: "adidas".to_string(),
        };
    }

    if host_matches(&host, "terabyteshop.com.br") {
        return StoreInfo {
            name: "TerabyteShop".to_string(),
            key: "terabyteshop".to_string(),
        };
    }

    if host_matches(&host, "pichau.com.br") {
        return StoreInfo {
            name: "Pichau".to_string(),
            key: "pichau".to_string(),
        };
    }

    if host_matches(&host, "underarmour.com.br") {
        return StoreInfo {
            name: "Under Armour".to_string(),
            key: "under_armour".to_string(),
        };
    }

    if host_matches(&host, "olympikus.com.br") {
        return StoreInfo {
            name: "Olympikus".to_string(),
            key: "olympikus".to_string(),
        };
    }

    if host_matches(&host, "mizuno.com.br") {
        return StoreInfo {
            name: "Mizuno".to_string(),
            key: "mizuno".to_string(),
        };
    }

    if host_matches(&host, "tf.com.br") {
        return StoreInfo {
            name: "Track&Field".to_string(),
            key: "track_field".to_string(),
        };
    }

    if host_matches(&host, "hering.com.br") {
        return StoreInfo {
            name: "Hering".to_string(),
            key: "hering".to_string(),
        };
    }

    if host_matches(&host, "usereserva.com") {
        return StoreInfo {
            name: "Reserva".to_string(),
            key: "reserva".to_string(),
        };
    }

    if host_matches(&host, "fastshop.com.br") {
        return StoreInfo {
            name: "Fast Shop".to_string(),
            key: "fast_shop".to_string(),
        };
    }

    if host_matches(&host, "shop.samsung.com") {
        return StoreInfo {
            name: "Samsung Brasil".to_string(),
            key: "samsung".to_string(),
        };
    }

    if host_matches(&host, "electrolux.com.br") {
        return StoreInfo {
            name: "Electrolux".to_string(),
            key: "electrolux".to_string(),
        };
    }

    if host_matches(&host, "drogariasaopaulo.com.br") {
        return StoreInfo {
            name: "Drogaria São Paulo".to_string(),
            key: "drogaria_sp".to_string(),
        };
    }

    if host_matches(&host, "paguemenos.com.br") {
        return StoreInfo {
            name: "Pague Menos".to_string(),
            key: "pague_menos".to_string(),
        };
    }

    if host_matches(&host, "magazineluiza.com.br") {
        return StoreInfo {
            name: "Magazine Luiza".to_string(),
            key: "magazineluiza".to_string(),
        };
    }

    if host_matches(&host, "netshoes.com.br") {
        return StoreInfo {
            name: "Netshoes".to_string(),
            key: "netshoes".to_string(),
        };
    }

    if host_matches(&host, "centauro.com.br") {
        return StoreInfo {
            name: "Centauro".to_string(),
            key: "centauro".to_string(),
        };
    }

    if host_matches(&host, "kabum.com.br") {
        return StoreInfo {
            name: "KaBuM!".to_string(),
            key: "kabum".to_string(),
        };
    }

    if host_matches(&host, "casasbahia.com.br") {
        return StoreInfo {
            name: "Casas Bahia".to_string(),
            key: "casas_bahia".to_string(),
        };
    }

    if host_matches(&host, "buscape.com.br") {
        return StoreInfo {
            name: "Buscapé".to_string(),
            key: "buscape".to_string(),
        };
    }

    if host_matches(&host, "decathlon.com.br") {
        return StoreInfo {
            name: "Decathlon".to_string(),
            key: "decathlon".to_string(),
        };
    }

    let cleaned = host
        .strip_prefix("www.")
        .or_else(|| host.strip_prefix("m."))
        .unwrap_or(&host)
        .to_string();

    StoreInfo {
        name: cleaned,
        key: "generic".to_string(),
    }
}

pub fn detect_store_name(raw_url: &str) -> String {
    detect_store(raw_url).name
}
