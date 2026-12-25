// Every dish name of the dataset: its picture, and how wide it is on the plate (in percent)
const PICTURES = {
  "Aloo Paratha": ["aloo-paratha", 70],
  "Bhel Puri": ["bhel-puri", 60],
  "Butter Chicken": ["butter-chicken", 70],
  "Chettinad Chicken": ["chettinad-chicken", 70],
  "Chicken Kathi Roll": ["chicken-kathi-roll", 72],
  "Chilli Paneer": ["chilli-paneer", 70],
  "Chocolate Brownie": ["chocolate-brownie", 60],
  "Chole Bhature": ["chole-bhature", 76],
  "Crab Masala": ["crab-masala", 70],
  "Dabeli": ["dabeli", 70],
  "Dal Makhani": ["dal-makhani", 60],
  "Egg Biryani": ["egg-biryani", 66],
  "Egg Fried Rice": ["egg-fried-rice", 66],
  "Fish Fry": ["fish-fry", 68],
  "Fruit Custard": ["fruit-custard", 56],
  "Grilled Chicken Bowl": ["grilled-chicken-bowl", 60],
  "Gulab Jamun": ["gulab-jamun", 56],
  "Hyderabadi Chicken Biryani": ["hyderabadi-chicken-biryani", 66],
  "Idli Sambar": ["idli-sambar", 72],
  "Jeera Rice": ["jeera-rice", 66],
  "Kadai Paneer": ["kadai-paneer", 66],
  "Kung Pao Chicken": ["kung-pao-chicken", 70],
  "Lemon Rice": ["lemon-rice", 66],
  "Masala Dosa": ["masala-dosa", 90],
  "Medu Vada": ["medu-vada", 72],
  "Millet Khichdi": ["millet-khichdi", 60],
  "Mutton Biryani": ["mutton-biryani", 66],
  "Mysore Masala Dosa": ["mysore-masala-dosa", 90],
  "Paneer Biryani": ["paneer-biryani", 66],
  "Paneer Butter Masala": ["paneer-butter-masala", 60],
  "Paneer Tikka Salad": ["paneer-tikka-salad", 60],
  "Pani Puri": ["pani-puri", 64],
  "Pav Bhaji": ["pav-bhaji", 76],
  "Peanut Chikki": ["peanut-chikki", 58],
  "Prawn Curry": ["prawn-curry", 70],
  "Quinoa Salad": ["quinoa-salad", 60],
  "Rasmalai": ["rasmalai", 56],
  "Rava Upma": ["rava-upma", 62],
  "Rogan Josh": ["rogan-josh", 70],
  "Schezwan Fried Rice": ["schezwan-fried-rice", 66],
  "Sprouts Chaat": ["sprouts-chaat", 60],
  "Vada Pav": ["vada-pav", 70],
  "Veg Dum Biryani": ["veg-dum-biryani", 66],
  "Veg Hakka Noodles": ["veg-hakka-noodles", 64],
  "Veg Manchurian": ["veg-manchurian", 70],
  "Veg Thali": ["veg-thali", 78],
}

/** "Rava Upma (Regular)" uses the picture of "Rava Upma". */
export function pictureOf(dishName) {
  const [file, width] = PICTURES[dishName.split(' (')[0]] ?? [null, 0]
  return file && { src: `/img/${file}.webp`, width }
}

export const rupees = (amount) => '₹' + amount.toLocaleString('en-IN')
