package com.wojtek.activepathfinder

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.ai.client.generativeai.GenerativeModel
import kotlinx.coroutines.launch


class MapViewModel : ViewModel() {

    // Inicjalizacja usług Firebase
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // Wewnątrz ViewModelu mamy MutableLiveData (możemy je modyfikować),
    // a na zewnątrz wystawiamy tylko LiveData (tylko do odczytu)
    private val _routesList = MutableLiveData<List<DocumentSnapshot>?>()
    val routesList: LiveData<List<DocumentSnapshot>?> get() = _routesList

    private val _favoritesList = MutableLiveData<List<DocumentSnapshot>?>()
    val favoritesList: LiveData<List<DocumentSnapshot>?> get() = _favoritesList

    private val _toastMessage = MutableLiveData<String>()
    val toastMessage: LiveData<String> get() = _toastMessage


    private val _routeDescriptionAi = MutableLiveData<String>()
    val routeDescriptionAi: LiveData<String> get() = _routeDescriptionAi

    // // Zmienne przechowujące tymczasowy stan aktualnie wybranej trasy
    var currentRouteId: String? = null
    var currentRouteName: String? = null

    // Inicjalizacja Gemini AI
    private val generativeModel = GenerativeModel(
        modelName = "gemini-2.5-flash",
        apiKey = "AIzaSyAImbLxsoutYhF_O0k_6KWUqSdjTNStILU"
    )

    // Pobieranie listy tras dopasowanych do lokalizacji
    fun fetchRoutesNearUser(city: String) {
        db.collection("api_routes")
            .whereEqualTo("city", city)
            .get()
            .addOnSuccessListener { snapshot ->
                if (snapshot == null || snapshot.isEmpty) {
                    _routesList.value = emptyList()
                } else {
                    _routesList.value = snapshot.documents // Wysyłanie danych do widoku
                }
            }
            .addOnFailureListener {
                _toastMessage.value = "Blad ładowania tras"
            }
    }

    // Zapisywanie trasy do ulubionych
    fun addCurrentRouteToFavorites() {
        val userId = auth.currentUser?.uid
        val routeId = currentRouteId
        val routeName = currentRouteName

        if (userId == null) {
            _toastMessage.value = "Zaloguj sie najpierw"
            return
        }

        if (routeId == null || routeName == null) {
            _toastMessage.value = "Wybierz trase"
            return
        }

        val favoriteData = mapOf(
            "userId" to userId,
            "routeId" to routeId,
            "routeName" to routeName,
            "timestamp" to System.currentTimeMillis()
        )

        db.collection("favorite_routes")
            .document("${userId}_${routeId}")
            .set(favoriteData)
            .addOnSuccessListener {
                _toastMessage.value = "Dodano do ulubionych!"
            }
            .addOnFailureListener {
                _toastMessage.value = "Blad zapisu w chmurze"
            }
    }


    // Pobieranie ulubionych tras tylko zalogowanego użytkownika
    fun fetchFavoriteRoutes() {
        val userId = auth.currentUser?.uid
        if (userId == null) {
            _toastMessage.value = "Zaloguj się najpierw"
            return
        }

        db.collection("favorite_routes")
            .whereEqualTo("userId", userId)
            .get()
            .addOnSuccessListener { snapshot ->
                if (snapshot == null || snapshot.isEmpty) {
                    _favoritesList.value = emptyList()
                } else {
                    _favoritesList.value = snapshot.documents // Wysyłanie danych do widoku
                }
            }
            .addOnFailureListener {
                _toastMessage.value = "Błąd bazy danych ulubionych"
            }
    }

    fun deleteRouteFromFavorites(docId: String, callback: () -> Unit) {
        db.collection("favorite_routes").document(docId).delete()
            .addOnSuccessListener {
                _toastMessage.value = "Usunięto!"
                callback()
            }
            .addOnFailureListener {
                _toastMessage.value = "Błąd"
            }
    }


    // Pobieranie opisów tras za pomocą Gemini API
    fun generateRouteDescriptionWithAi(
        routeName: String,
        city: String,
        distance: Double,
        startLat: Double,
        startLng: Double
    ) {
        viewModelScope.launch {
            try {
                _toastMessage.value = "Pytam sztuczną inteligencję o opis... ⏳"

                // prompt
                val prompt = """
                    Jesteś profesjonalnym, lokalnym przewodnikiem rowerowym. 
                    Napisz fascynujący, unikalny opis (maksymalnie 3-4 zdania) dla poniższej trasy.
                    
                    Szczegóły trasy:
                    - Nazwa trasy w naszej bazie: $routeName
                    - Miasto: $city
                    - Długość: $distance km
                    - Współrzędne startu: $startLat, $startLng
                    
                    Instrukcje:
                    1. Wykorzystaj podane współrzędne startu, aby domyślić się z jakiej dzielnicy, parku lub ulicy startuje trasa i wspomnij o tym (ale nie wypisuj samych cyfr współrzędnych w odpowiedzi!).
                    2. Uwzględnij długość trasy (np. jeśli jest krótka, nazwij ją relaksacyjną; jeśli długa - wyzwaniem).
                    3. Skup się na konkretach: jakie jezioro, las, czy zabytek można tam spotkać.
                """.trimIndent()

                // Wysłanie do api
                val response = generativeModel.generateContent(prompt)

                _routeDescriptionAi.value = response.text ?: "Brak opisu."

            } catch (e: Exception) {
                e.printStackTrace()
                _routeDescriptionAi.value = "Błąd serwera: ${e.message}"
            }
        }
    }
}