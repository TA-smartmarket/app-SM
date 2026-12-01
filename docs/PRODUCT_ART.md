# Demo product artwork

The catalog uses twelve generated cutouts: six images for demo products P001–P006 and one image for each of the six other categories. They are bundled locally as 512 × 512 transparent PNGs in `app/src/main/res/drawable-nodpi/`; each is about 200–440 KB. Category images are reused across products in that category. Images are illustrative, not photographs of actual stock or brands.

The source prompts used the built-in image generation tool with transparent background, centered square composition, soft studio light, and no logos, labels, hands, or people:

| Product | Subject |
| --- | --- |
| P001 Keripik Kentang | Golden potato chips in an unbranded kraft pouch, loose chips beside it. |
| P002 Keripik Singkong | Thin cassava chips in an unbranded kraft pouch, loose chips beside it. |
| P003 Snack Jagung | Golden corn curls in an unbranded orange pouch, loose curls beside it. |
| P004 Keripik Pisang | Banana chips in an unbranded cream pouch with a small banana beside it. |
| P005 Kacang Panggang | Roasted peanuts in an unbranded kraft pouch. |
| P006 Popcorn Karamel | Caramel popcorn in an unbranded kraft pouch. |
| Biskuit | Wheat crackers and chocolate biscuits beside a plain pouch. |
| Makanan Instan | Bowl of Indonesian instant noodles with a plain packet. |
| Susu | Plain milk carton and a glass of milk. |
| Roti | Sliced bread loaf in unbranded paper wrap. |
| Minuman | Iced tea bottle and glass. |
| Sarapan | Cereal flakes with milk and a plain box. |

The generated 1024 × 1024 PNGs were resampled to 512 × 512 with transparent alpha retained to reduce APK size and decode cost. The selection in `MainActivity.kt` first checks product ID, then category; the same image is reused in catalog, detail, and basket screens.
