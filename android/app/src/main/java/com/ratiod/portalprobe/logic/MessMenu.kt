// The mess menu. First generated from the web app's messMenu.ts; this file is the source now.
package com.ratiod.portalprobe.logic

data class MealTiming(val start: String, val end: String, val label: String)

object MessMenu {
    val timings: Map<String, MealTiming> = mapOf(
        "breakfast" to MealTiming("07:00", "09:00", "7:00 AM – 9:00 AM"),
        "lunch" to MealTiming("11:30", "13:30", "11:30 AM – 1:30 PM"),
        "snacks" to MealTiming("16:30", "17:30", "4:30 PM – 5:30 PM"),
        "dinner" to MealTiming("19:30", "21:00", "7:30 PM – 9:00 PM"),
    )
    val weekly: Map<String, Map<String, List<String>>> = mapOf(
        "monday" to mapOf(
            "breakfast" to listOf("Bread", "Butter", "Jam", "Ghee Pongal", "Sambar", "Coconut Chutney", "Vadai", "Tea / Coffee / Milk", "Boiled Egg (1 Piece)", "Chapathi", "Aloo Rajma Masala"),
            "lunch" to listOf("Payasam", "Poori", "Potato Masala", "Variety Rice", "Steamed Rice", "Sambar", "Dal Lasooni", "Tomato Rasam", "Kadai Vegetable", "Raw Banana Chops", "Special Fryums", "Butter Milk", "Pickle"),
            "snacks" to listOf("Pav Bhaji", "Tea / Coffee"),
            "dinner" to listOf("Malabar Paratha / Veech Paratha", "Mix Veg Kuruma", "Moli Dosa", "Idly", "Podi", "Coconut Chutney", "Steamed Rice", "Chilli Sambar", "Jeera Dal", "Rasam", "Aloo Capsicum", "Pickle", "Fryums", "Veg Salad", "Banana", "Mutton Gravy", "Chicken Gravy"),
        ),
        "tuesday" to mapOf(
            "breakfast" to listOf("Bread", "Butter", "Jam", "Idly", "Veg Kosthu", "Special Chutney", "Poha", "Mint Chutney", "Tea / Coffee / Milk", "Masala Omlet (1 Piece)", "Masala Omlet"),
            "lunch" to listOf("Millet Sweet", "Ghee Chapathi", "Aloo Mutter Paneer Masala", "Bahara Pulao", "Steamed Rice", "Masala Sambar", "Bagara Dal", "Cabbage Thoran", "Pepper Rasam", "Lauki Subji", "Pickle", "Sambar", "Banana", "Fryums"),
            "snacks" to listOf("Boiled Peanut / Black Channa Sundal", "Tea / Coffee"),
            "dinner" to listOf("Chapathi", "Navaratna Khurma", "Fried Rice / Noodles", "Pastha", "Manchurian Gravy", "Crispy Vegetable", "Steamed Rice", "Rasam", "Dal Fry", "Pickle", "Fryums", "Veg-Salad", "Milk", "Special Fruits", "Chicken Gravy"),
        ),
        "wednesday" to mapOf(
            "breakfast" to listOf("Bread", "Butter", "Jam", "Rava Pongal", "Coconut Chutney", "Poori", "Mutter Masala", "Tea / Coffee / Milk"),
            "lunch" to listOf("Chapathi", "Soya Kasa", "Jeera Pulav", "Steamed Rice", "Mysore Dal Fry", "Kadi Pakoda", "Garlic Rasam", "Aloo Palak OR Aloo Parwal", "Yam Double Beans Roast", "Pickle", "Fryums", "Butter Milk"),
            "snacks" to listOf("Veg Puff / Sweet Bun", "Tea / Coffee"),
            "dinner" to listOf("Chapathi", "Steamed Rice", "Dal Tadka", "Chicken Masala / Chilli Chicken", "Paneer Butter Masala", "Rasam", "Pickle", "Fryums", "Veg Salad", "Milk", "Banana", "Chicken Gravy"),
        ),
        "thursday" to mapOf(
            "breakfast" to listOf("Bread", "Butter", "Jam", "Chapathi", "Dal Masala", "Adiyappam Sevai (Lemon & Masala Flavour)", "Coconut Chutney", "Boiled Egg (1 Piece)", "Banana", "Tea / Coffee", "Boiled Milk"),
            "lunch" to listOf("Luchi", "Kashmiri Dum Aloo", "Onion Pulao", "Punjabi Dal Tadka", "Bindi Toriyala", "Steamed Rice", "Kichambali", "Sambar", "Garlic Rasam", "Beetroot Poriyal", "Pickle", "Fryums", "Butter Milk"),
            "snacks" to listOf("Pani Poori (or) Mixture", "Tea / Coffee"),
            "dinner" to listOf("Ghee Pulao / Kaji Pulao (Basmati Rice)", "Chapathi", "Rava Masala", "Steamed Rice", "Chole Dal Fry", "Rasam", "Aloo Peanut Masala", "Fryums", "Pickle", "Veg Salad", "Milk", "Ice Cream", "Chicken Gravy"),
        ),
        "friday" to mapOf(
            "breakfast" to listOf("Bread", "Butter", "Jam", "Onion Uthappam", "Idly", "Podi", "Oil", "Chilli Sambar", "Kara Chutney", "Ghee Chapathi", "Aloo Choliya", "Tea / Coffee / Milk", "Boiled Egg (1 Piece)"),
            "lunch" to listOf("Special Dry Jamun / Bread Halwa", "Veg Briyani", "Mix Raitha", "Besibelabath", "Curd Rice", "Steamed Rice", "Tomato Rasam", "Aloo Gobi Adaraki", "Moongdal Tadka", "Pickle", "Potato Chips"),
            "snacks" to listOf("Bonda / Keera Vada", "Chutney", "Tea / Coffee"),
            "dinner" to listOf("Chole Bhatura", "Steamed Rice", "Tomato Dal", "Sambar", "Rava Upma", "Coconut Chutney", "Rasam", "Mixed Veg Poriyal", "Pickle", "Fryums", "Banana", "Veg Salad", "Milk", "Mutton Gravy"),
        ),
        "saturday" to mapOf(
            "breakfast" to listOf("Bread", "Butter", "Jam", "Chapathi", "Aloo Meal Maker Kasa", "Semiyaa Kichadi", "Coconut Chutney", "Tea / Coffee / Milk", "Boiled Egg (1 Piece)"),
            "lunch" to listOf("Poori", "White Peas Masala", "Veg Pulao", "Steamed Rice", "Dal Makhni", "Aloo Tindli", "Vathakuzhambu", "Kootu", "Jeera Rasam", "Pickle", "Special Fryums", "Butter Milk"),
            "snacks" to listOf("Cake (or) Brownie / Muffin", "Tea / Coffee"),
            "dinner" to listOf("Sweet", "Panjabi Paratha", "Gobi Capsicum", "French Fry", "Steamed Rice", "Mysore Dal Fry", "Veg Idly", "Idly Podi", "Oil", "Chutney", "Tiffen Sambar", "Rasam", "Pickle", "Fryums", "Veg Salad", "Milk", "Special Fruit", "Fish Gravy"),
        ),
        "sunday" to mapOf(
            "breakfast" to listOf("Bread", "Butter", "Jam", "Chole Poori", "Veg Upma", "Coconut Chutney", "Tea / Coffee / Milk", "Herbal Kanji"),
            "lunch" to listOf("Chapathi", "Chicken (Pepper / Kadai)", "Paneer Butter Masala (or) Kadai Paneer", "Dal Dhadka", "Ghee Pulao", "Steamed Rice", "Garlic Rasam", "Poriyal", "Pickle", "Fryums", "Butter Milk", "Chicken Gravy"),
            "snacks" to listOf("Corn / Bajji Chutney (OR) Juice", "Tea / Coffee"),
            "dinner" to listOf("Variety Stuffing Paratha", "Curd", "Steamed Rice", "Hara Moong Dal Tadka", "Drumstick Sambar", "Poriyal", "Rasam", "Pickle", "Fryums", "Veg Salad", "Milk", "Ice Cream", "Chicken Gravy"),
        ),
    )
}
