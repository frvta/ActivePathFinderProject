package com.wojtek.activepathfinder

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.wojtek.activepathfinder.databinding.FragmentFavoritesBinding

class FavoritesFragment : Fragment() {

    private var _binding: FragmentFavoritesBinding? = null
    private val binding get() = _binding!!

    // Inicjalizacja usług Firebase
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFavoritesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        loadFavoriteRoutes() // // Uruchomienie pobierania danych z chmury po załadowaniu ekranu
    }

    private fun loadFavoriteRoutes() {
        val userId = auth.currentUser?.uid
        if (userId == null) {
            binding.tvNoFavorites.text = "Zaloguj się, aby zobaczyć ulubione."
            binding.tvNoFavorites.visibility = View.VISIBLE
            return
        }

        // Pobieramy trasy polubione przez konkretnego użytkownika
        db.collection("favorite_routes")
            .whereEqualTo("userId", userId)
            .get()
            .addOnSuccessListener { snapshot ->
                // Sprawdzamy czy użytkownik ma jakieś ulubione
                if (snapshot == null || snapshot.isEmpty) {
                    binding.tvNoFavorites.visibility = View.VISIBLE
                    return@addOnSuccessListener
                }

                // Ukrywamy komunikat o braku tras, bo znaleźliśmy dane
                binding.tvNoFavorites.visibility = View.GONE

                // Tworzymy kafelki dla każdej polubionej trasy
                for (doc in snapshot.documents) {
                    val routeName = doc.getString("routeName") ?: "Trasa"


                    val itemView = layoutInflater.inflate(R.layout.item_route, binding.favoritesContainer, false)
                    val tvName = itemView.findViewById<TextView>(R.id.tvRouteName)
                    val tvDetails = itemView.findViewById<TextView>(R.id.tvRouteDetails)
                    val btnShow = itemView.findViewById<Button>(R.id.btnSelectRoute)

                    // Ustawiamy dane na kafelku
                    tvName.text = routeName
                    tvDetails.text = "Zapisano w chmurze"

                    // Zmieniamy tekst przycisku na kafelku z "Pokaż" na "Usuń" na wypadek gdyby chciał odlubić trasę
                    btnShow.text = "Usuń"
                    btnShow.setTextColor(Color.RED)

                    // Obsługa usuwania z ulubionych po kliknięciu "Usuń"
                    btnShow.setOnClickListener {
                        db.collection("favorite_routes")
                            .document(doc.id) // Usuwamy ID dokumentu (czyli naszym kluczu złożonym z MapViewModel)
                            .delete()
                            .addOnSuccessListener {
                                Toast.makeText(requireContext(), "Usunięto z ulubionych", Toast.LENGTH_SHORT).show()
                                // Usuwamy kafelek fizycznie z widoku ekranu
                                binding.favoritesContainer.removeView(itemView)

                                // Jeśli usunęliśmy ostatni element, przywracamy komunikat o pustej liście
                                if (binding.favoritesContainer.childCount <= 2) {
                                    binding.tvNoFavorites.visibility = View.VISIBLE
                                }
                            }
                    }

                    // Dodajemy gotowy kafelek do pionowego kontenera na ekranie
                    binding.favoritesContainer.addView(itemView)
                }
            }
            .addOnFailureListener {
                Toast.makeText(requireContext(), "Błąd pobierania ulubionych", Toast.LENGTH_SHORT).show()
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}