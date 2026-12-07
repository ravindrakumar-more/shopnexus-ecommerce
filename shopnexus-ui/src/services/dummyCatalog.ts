import type { Category, Product, ProductQuery, Review } from '@/types';

const img = (id: number) => `https://images.pexels.com/photos/${id}/pexels-photo-${id}.jpeg?auto=compress&cs=tinysrgb&h=750&w=600`;

let seq = 0;
function p(
  brand: string,
  title: string,
  category: string,
  price: number,
  mrp: number,
  rating: number,
  ratingCount: number,
  stock: number,
  images: number[],
  description: string,
  highlights: string[],
  badge?: string,
): Product {
  seq += 1;
  return {
    id: `sn-${seq}`,
    title,
    brand,
    category,
    price,
    mrp,
    rating,
    ratingCount,
    stock,
    images: images.map(img),
    description,
    highlights,
    badge,
  };
}

const CATALOG: Product[] = [
  // ---------------- Mobiles & Laptops ----------------
  p('Nexus', 'Nexus Aura 5G (Frost Silver, 256 GB)', 'electronics', 26499, 32999, 4.4, 18432, 42,
    [7068406, 12360229, 11772523],
    'A flagship-grade 5G smartphone with a 120 Hz AMOLED display, 64 MP OIS camera and 2-day battery life.',
    ['8 GB RAM | 256 GB ROM', '120 Hz AMOLED display', '64 MP OIS triple camera', '5000 mAh battery'], 'Deal of the Day'),
  p('Nexus', 'Nexus Aura Pro (Midnight, 512 GB)', 'electronics', 41299, 51999, 4.6, 9210, 18,
    [12360229, 37467615, 7068406],
    'The Pro model brings a periscope telephoto lens, titanium frame and 45 W fast charging.',
    ['12 GB RAM | 512 GB ROM', 'Periscope telephoto lens', '45 W fast charging'], undefined),
  p('Voltix', 'Voltix Book Air 14 (Core i5 12th Gen)', 'electronics', 48990, 61990, 4.3, 5412, 25,
    [6968164, 93405, 8533587],
    'A featherlight 1.2 kg laptop with a 14-inch 2.2K display, all-day battery and backlit keyboard.',
    ['Intel Core i5 12th Gen', '16 GB DDR5 | 512 GB SSD', '2.2K IPS display', '1.2 kg light'], 'Limited Stock'),
  p('Voltix', 'Voltix Book Pro 16 (Ultra 7)', 'electronics', 88990, 109990, 4.7, 2214, 9,
    [8533592, 38009570, 93405],
    'Creator-class performance with Intel Ultra 7, 32 GB RAM and a colour-accurate 16-inch OLED panel.',
    ['Intel Ultra 7', '32 GB RAM | 1 TB SSD', '16-inch 3K OLED', 'Aluminium chassis'], undefined),
  p('Nexus', 'Nexus Nova 5G (Ocean Blue, 128 GB)', 'electronics', 15499, 20999, 4.1, 32871, 60,
    [11772523, 37467615, 12360229],
    'Big-battery 5G value champion with 50 MP camera, 33 W charging and clean bloat-free software.',
    ['6 GB RAM | 128 GB ROM', '50 MP AI camera', '6000 mAh battery'], 'Big Saving Days'),

  // ---------------- Audio ----------------
  p('EchoWave', 'EchoWave Studio Over-Ear ANC Headphones', 'audio', 5499, 9999, 4.5, 12045, 35,
    [8356854, 10942520, 29407274],
    'Hybrid active noise cancellation, 60-hour battery and plush memory-foam ear cushions.',
    ['Hybrid ANC', '60 hr playback', 'Bluetooth 5.3', 'Fast charge: 10 min = 8 hr'], 'Deal of the Day'),
  p('EchoWave', 'EchoWave Buds Air True Wireless', 'audio', 2299, 4499, 4.2, 45871, 88,
    [33298189, 10942520],
    'Featherweight TWS buds with quad-mic ENC, ultra-low-latency gaming mode and IPX5 sweat resistance.',
    ['Quad-mic ENC', '50 hr with case', 'IPX5 water resistant'], undefined),
  p('EchoWave', 'EchoWave DJ One Monitoring Headphones', 'audio', 7499, 12499, 4.6, 3105, 14,
    [29407274, 3081173, 8356854],
    'Studio-tuned 40 mm drivers with a flat response for mixing, mastering and critical listening.',
    ['40 mm studio drivers', 'Detachable cable', 'Foldable design'], 'Limited Stock'),
  p('EchoWave', 'EchoWave Sport Neckband', 'audio', 1299, 2499, 4.0, 15230, 120,
    [3081173, 33298189],
    'Magnetic buds, 12 mm bass drivers and a 30-hour battery in a flexible sweat-proof neckband.',
    ['12 mm bass drivers', '30 hr battery', 'IPX5 rated'], undefined),

  // ---------------- Footwear ----------------
  p('Stride', 'Stride Cloudrunner Running Shoes', 'footwear', 2799, 4999, 4.3, 9821, 55,
    [12628400, 39525839, 1456733],
    'Responsive foam midsole with a breathable knit upper — built for daily runs and long walks.',
    ['Responsive EVA foam', 'Breathable knit upper', 'Weight: 240 g'], 'Big Saving Days'),
  p('Stride', 'Stride Court Classic Sneakers', 'footwear', 1999, 3499, 4.1, 15422, 70,
    [39525839, 8979071, 12628400],
    'A timeless court silhouette in full-grain leather with a cushioned ortholite insole.',
    ['Full-grain leather', 'Ortholite insole', 'Non-marking outsole'], undefined),
  p('Stride', 'Stride Highline High-Tops', 'footwear', 3299, 5999, 4.4, 4310, 28,
    [7857501, 8979071, 38914244],
    'Statement high-tops with padded ankle support and a chunky traction sole.',
    ['Padded ankle collar', 'Traction rubber sole', 'Premium suede panels'], undefined),
  p('Stride', 'Stride Flex Everyday Slip-Ons', 'footwear', 999, 1999, 3.9, 8012, 95,
    [38914244, 1456733, 7857501],
    'Slip-on comfort with a memory-foam footbed — perfect for errands and casual Fridays.',
    ['Memory-foam footbed', 'Machine washable', 'Slip resistant'], undefined),

  // ---------------- Watches ----------------
  p('Chronova', 'Chronova Skeleton Automatic', 'watches', 6499, 12999, 4.5, 3120, 16,
    [7627873, 33511755, 9204686],
    'Exhibition caseback reveals a self-winding movement — skeleton dial with Roman indices.',
    ['Automatic movement', 'Skeleton dial', '5 ATM water resistant'], 'Limited Stock'),
  p('Chronova', 'Chronova Field Chronograph', 'watches', 4299, 8999, 4.3, 5240, 33,
    [9204686, 19793735, 7627873],
    'A rugged chronograph with luminous hands, date window and a solid stainless case.',
    ['Quartz chronograph', 'Luminous hands', 'Stainless steel case'], undefined),
  p('Chronova', 'Chronova Minimal Slim Watch', 'watches', 2499, 4999, 4.2, 7712, 48,
    [33511755, 12823845, 8401620],
    'A 6 mm ultra-slim dress watch with mesh strap that slides under any cuff.',
    ['6 mm ultra slim', 'Mesh strap', 'Sapphire-coated glass'], undefined),
  p('Chronova', 'Chronova Gold Heritage Edition', 'watches', 8999, 16999, 4.6, 1489, 7,
    [19793735, 12823845, 33511755],
    'Gold-tone heritage piece with a hand-brushed dial and genuine leather band.',
    ['Gold-tone finish', 'Genuine leather band', '2-year warranty'], 'Deal of the Day'),

  // ---------------- Fashion ----------------
  p('Wovenly', 'Wovenly Organic Cotton Tee (Pack of 2)', 'fashion', 799, 1599, 4.2, 21430, 150,
    [2112648, 581087, 7319172],
    'Pre-shrunk 180 GSM organic cotton tees with a regular fit and reinforced shoulder seams.',
    ['100% organic cotton', '180 GSM fabric', 'Pack of 2'], undefined),
  p('Wovenly', 'Wovenly Casual Oversized Shirt', 'fashion', 1199, 2499, 4.0, 8812, 64,
    [7319172, 6347892, 2112648],
    'A relaxed oversized fit in airy cotton-linen blend — pairs with everything.',
    ['Cotton-linen blend', 'Oversized fit', 'Side vent hem'], undefined),
  p('Wovenly', 'Wovenly Everyday Capsule Wardrobe Set', 'fashion', 2999, 5999, 4.4, 1932, 21,
    [6347892, 35717265, 581087],
    'A curated 5-piece mix-and-match capsule that packs into a week of outfits.',
    ['5-piece set', 'Mix and match', 'Travel friendly'], 'Big Saving Days'),
  p('Wovenly', 'Wovenly Streetwear Jacket', 'fashion', 3499, 6999, 4.5, 2410, 18,
    [35717265, 7319172, 6347892],
    'Water-resistant shell with brushed inner lining and ribbed cuffs for a clean drape.',
    ['Water-resistant shell', 'Brushed lining', 'Ribbed cuffs'], undefined),

  // ---------------- Home ----------------
  p('Hearth', 'Hearth Velvet Accent Sofa (3 Seater)', 'home', 24999, 39999, 4.4, 812, 6,
    [5998030, 6263971, 5824490],
    'A deep-seat 3-seater in stain-resistant velvet with solid-wood frame and 3-year warranty.',
    ['Stain-resistant velvet', 'Solid sheesham frame', '3-year warranty'], 'Limited Stock'),
  p('Hearth', 'Hearth Arc Metal Floor Lamp', 'home', 3499, 6499, 4.3, 2104, 26,
    [2249958, 18873546, 9704133],
    'A sculptural arc lamp with a matte finish and stepless dimming for warm evening light.',
    ['Stepless dimming', 'Matte metal finish', 'E27 compatible'], undefined),
  p('Hearth', 'Hearth Oak Nightstand with Drawer', 'home', 2799, 4999, 4.1, 1540, 31,
    [2082092, 5824490, 5311055],
    'Compact oak nightstand with a soft-close drawer and cable pass-through at the back.',
    ['Soft-close drawer', 'Cable pass-through', 'Engineered oak'], undefined),
  p('Hearth', 'Hearth Vintage Table Clock & Decor Set', 'home', 1899, 3499, 4.0, 622, 40,
    [9704133, 5311055, 18873546],
    'A vintage-inspired clock and shelf decor set that adds character to any corner.',
    ['Vintage finish', 'Silent quartz movement', 'Set of 3'], undefined),

  // ---------------- Beauty ----------------
  p('Botania', 'Botania Glow Ritual Skincare Set', 'beauty', 1499, 2999, 4.5, 9321, 58,
    [5632335, 12969358, 16008945],
    'A 4-step routine with vitamin C serum, gel cleanser, moisturiser and SPF 50 sunscreen.',
    ['Vitamin C serum', 'SPF 50 sunscreen', 'Dermat tested', 'Paraben free'], 'Deal of the Day'),
  p('Botania', 'Botania Silk Finish Foundation', 'beauty', 899, 1699, 4.2, 6120, 74,
    [40949045, 29709958, 12969358],
    'Medium-buildable coverage with a satin finish in 12 inclusive shades.',
    ['12 shades', 'Satin finish', 'Non-comedogenic'], undefined),
  p('Botania', 'Botania Daily Cleanse Combo', 'beauty', 649, 1299, 4.1, 3311, 92,
    [16008945, 5632335, 40949045],
    'Foam-free gentle cleanser and micellar water duo for everyday skincare.',
    ['Foam-free formula', 'pH balanced', 'Sensitive skin safe'], undefined),
  p('Botania', 'Botania Night Repair Duo', 'beauty', 1799, 3499, 4.6, 2210, 23,
    [12969358, 16008945, 29709958],
    'Retinol night cream paired with a peptide eye gel for overnight repair.',
    ['Encapsulated retinol', 'Peptide eye gel', 'Fragrance free'], 'Limited Stock'),

  // ---------------- Appliances ----------------
  p('Chefio', 'Chefio PowerBlend 800W Blender', 'appliances', 2499, 4499, 4.3, 7420, 37,
    [30946801, 19599329, 37091063],
    '800 W copper motor with 4 stainless blades and 2 unbreakable jars for smoothies and chutneys.',
    ['800 W copper motor', '2 unbreakable jars', 'Overload protection'], 'Big Saving Days'),
  p('Chefio', 'Chefio Retro Kettle 1.7 L', 'appliances', 1299, 2499, 4.2, 5310, 45,
    [30946798, 37091063, 4816264],
    'A retro-styled 1.7 L kettle with rapid boil, dry-boil protection and cool-touch handle.',
    ['1.7 L capacity', 'Rapid boil 5 min', 'Dry-boil protection'], undefined),
  p('Chefio', 'Chefio BrewPro Espresso Machine', 'appliances', 12999, 19999, 4.6, 1120, 11,
    [4816264, 32355737, 19599329],
    '15-bar pump espresso machine with steam wand and pre-set single/double shot programs.',
    ['15-bar pump', 'Steam wand', 'Pre-set programs'], 'Limited Stock'),
  p('Chefio', 'Chefio Toast & Co Oven Toaster Grill', 'appliances', 4499, 7499, 4.1, 2890, 19,
    [37091063, 30946801, 32355737],
    '19 L OTG with convection, rotisserie and 3 heating modes for everyday baking.',
    ['19 L capacity', 'Convection + rotisserie', '3 heating modes'], undefined),
];

const CATEGORIES: Category[] = [
  { id: 'electronics', label: 'Electronics', image: img(7068406) },
  { id: 'audio', label: 'Audio', image: img(8356854) },
  { id: 'footwear', label: 'Footwear', image: img(12628400) },
  { id: 'watches', label: 'Watches', image: img(7627873) },
  { id: 'fashion', label: 'Fashion', image: img(2112648) },
  { id: 'home', label: 'Home', image: img(5998030) },
  { id: 'beauty', label: 'Beauty', image: img(5632335) },
  { id: 'appliances', label: 'Appliances', image: img(30946798) },
];

const CATEGORY_LABELS: Record<string, string> = Object.fromEntries(CATEGORIES.map((c) => [c.id, c.label]));

function seededReviews(productId: string): Review[] {
  const authors = [
    { name: 'Priya Sharma', titles: ['Worth every rupee', 'Very happy with it'], comments: ['Delivery was quick and the product matches the photos exactly. Quality feels premium for this price range.', 'Using it for two weeks now — no complaints so far. Would buy again.'] },
    { name: 'Arjun Mehta', titles: ['Good but could be better', 'Solid performer'], comments: ['Does the job well. Packaging was excellent. Minus one star because the colour is slightly darker than shown.', 'Great value at this price point. Recommended for daily use.'] },
    { name: 'Sana Iyer', titles: ['Excellent purchase', 'Loved it!'], comments: ['Bought during the sale and it exceeded expectations. Friends have already ordered after seeing mine.', 'Genuine product, sealed pack, and arrived a day early. Five stars from me.'] },
    { name: 'Vikram Rao', titles: ['Decent for the price'], comments: ['Build quality is good though it took a while to arrive. Customer support was responsive when I asked about the warranty.'] },
  ];
  const base = productId.split('').reduce((a, c) => a + c.charCodeAt(0), 0);
  return authors.slice(0, 3 + (base % 2)).map((a, i) => {
    const idx = (base + i) % a.titles.length;
    return {
      id: `${productId}-rev-${i}`,
      productId,
      userName: a.name,
      rating: [5, 4, 5, 4][(base + i) % 4],
      title: a.titles[idx],
      comment: a.comments[idx],
      date: new Date(Date.now() - ((base + i * 7) % 60) * 86400000).toISOString(),
      verified: true,
    };
  });
}

export const DUMMY_CATALOG = {
  categories: () => CATEGORIES,
  categoryLabel: (id: string) => CATEGORY_LABELS[id] ?? id,
  get: (id: string) => CATALOG.find((x) => x.id === id) ?? null,
  reviewsFor: (productId: string) => seededReviews(productId),
  query({ search, category, sort, minPrice, maxPrice, minRating }: ProductQuery = {}): { items: Product[]; total: number; source: 'dummy' | 'live' } {
    let items = [...CATALOG];
    if (category && category !== 'all') items = items.filter((x) => x.category === category);
    if (search) {
      const s = search.toLowerCase();
      items = items.filter((x) =>
        x.title.toLowerCase().includes(s) ||
        x.brand.toLowerCase().includes(s) ||
        (CATEGORY_LABELS[x.category] ?? x.category).toLowerCase().includes(s),
      );
    }
    if (minPrice != null) items = items.filter((x) => x.price >= minPrice!);
    if (maxPrice != null) items = items.filter((x) => x.price <= maxPrice!);
    if (minRating != null) items = items.filter((x) => x.rating >= minRating!);
    switch (sort) {
      case 'price-asc': items.sort((a, b) => a.price - b.price); break;
      case 'price-desc': items.sort((a, b) => b.price - a.price); break;
      case 'rating': items.sort((a, b) => b.rating - a.rating); break;
      case 'discount': items.sort((a, b) => (b.mrp - b.price) / b.mrp - (a.mrp - a.price) / a.mrp); break;
      default: break;
    }
    return { items, total: items.length, source: 'dummy' };
  },
};
