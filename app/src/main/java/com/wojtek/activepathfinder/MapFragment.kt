package com.wojtek.activepathfinder

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.location.Geocoder
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.PolylineOptions
import com.wojtek.activepathfinder.databinding.FragmentMapBinding
import org.json.JSONObject
import java.net.URL
import java.util.Locale

@SuppressLint("SetTextI18n")
class MapFragment : Fragment(), OnMapReadyCallback {

    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!

    // podpięcie pod cykl życia Fragmentu.
    private val viewModel: MapViewModel by viewModels()

    private var googleMap: GoogleMap? = null
    private lateinit var fusedLocationClient: FusedLocationProviderClient

    private var userCity: String = "Bydgoszcz"

    // Zarządzanie uprawnieniami lokalizacji
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            enableMyLocation()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity())

        // Ładowanie mapy google
        val mapFragment = childFragmentManager.findFragmentById(R.id.map) as SupportMapFragment?
        mapFragment?.getMapAsync(this)

        binding.btnTracking.text = "Propozycje"
        binding.btnTracking.setBackgroundColor(Color.BLUE)

        // Obsługa kliknięć przekazująca zadania do ViewModelu
        binding.btnTracking.setOnClickListener {
            viewModel.fetchRoutesNearUser(userCity)
        }

        binding.btnFavorite.setOnClickListener {
            viewModel.addCurrentRouteToFavorites()
        }

        binding.btnOpenFavorites.setOnClickListener {
            viewModel.fetchFavoriteRoutes()
        }

        setupObservers()
    }

    // Nasłuchiwanie zmian w LiveData z ViewModelu. Gdy dane się zmienią,
    //  interfejs aktualizuje się automatycznie.
    private fun setupObservers() {
        viewModel.toastMessage.observe(viewLifecycleOwner) { message ->
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }

        viewModel.routesList.observe(viewLifecycleOwner) { documents ->
            if (documents != null) {
                if (documents.isEmpty()) {
                    Toast.makeText(requireContext(), "Brak tras", Toast.LENGTH_SHORT).show()
                } else {
                    showRoutesBottomSheet(documents)
                }
            }
        }

        viewModel.favoritesList.observe(viewLifecycleOwner) { documents ->
            if (documents != null) {
                showFavoritesBottomSheet(documents)
            }
        }


        viewModel.routeDescriptionAi.observe(viewLifecycleOwner) { description ->
            if (description.isNotEmpty()) {
                // Wyskakujące okienko z opisem od AI
                android.app.AlertDialog.Builder(requireContext())
                    .setTitle("🤖 Przewodnik AI")
                    .setMessage(description)
                    .setPositiveButton("OK", null)
                    .show()
            }
        }
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        checkLocationPermissions()
    }

    private fun checkLocationPermissions() {
        context?.let { ctx ->
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                enableMyLocation()
            } else {
                requestPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun enableMyLocation() {
        googleMap?.let { map ->
            map.isMyLocationEnabled = true
            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                if (location != null) {
                    val currentLatLng = LatLng(location.latitude, location.longitude)
                    map.moveCamera(CameraUpdateFactory.newLatLngZoom(currentLatLng, 12f))

                    // Zamiana współrzędnych GPS (Lat/Lng) na nazwę miasta
                    try {
                        val geocoder = Geocoder(requireContext(), Locale.getDefault())
                        @Suppress("DEPRECATION")
                        val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
                        if (!addresses.isNullOrEmpty()) {
                            val city = addresses[0].locality
                            if (!city.isNullOrEmpty()) {
                                userCity = city
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    // Integracja z Google Directions API
    //  Pobiera kształt trasy

    private fun fetchAndDrawRouteFromGoogle(name: String, sLat: Double, sLng: Double, eLat: Double, eLng: Double, waypoint: String) {
        googleMap?.clear()

        val apiKey = "AIzaSyBZVBevkPdbL-YUXZ2iPQkelgEKjfQE0JY"


        // Budowa zapytania HTTP GET do serwerów Google
        val cleanWaypoint = waypoint.replace(" ", "")
        var url = "https://maps.googleapis.com/maps/api/directions/json?origin=$sLat,$sLng&destination=$eLat,$eLng&mode=bicycling&key=$apiKey"
        if (cleanWaypoint.isNotEmpty()) {
            url += "&waypoints=$cleanWaypoint"
        }

        Thread {
            try { // Pobranie danych, struktura JSON
                val response = URL(url).readText()
                val jsonResponse = JSONObject(response)
                val status = jsonResponse.getString("status")

                if (status == "OK") {
                    val routesArray = jsonResponse.getJSONArray("routes")
                    if (routesArray.length() > 0) {
                        val route = routesArray.getJSONObject(0)
                        val overviewPolyline = route.getJSONObject("overview_polyline").getString("points") // Wyciągnięcie ciągu znaków oznaczającego wektory trasy
                        val decodedPath = decodePolyline(overviewPolyline)

                        activity?.runOnUiThread { // Powrót na wątek główny w celu narysowania mapy
                            val polylineOptions = PolylineOptions().color(Color.BLUE).width(12f).addAll(decodedPath)
                            googleMap?.addPolyline(polylineOptions)
                            googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(sLat, sLng), 13f))

                            binding.btnFavorite.visibility = View.VISIBLE
                        }
                    }
                } else {
                    activity?.runOnUiThread {
                        Toast.makeText(requireContext(), status, Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }

    // Tworzenie interfejsu z listą tras
    private fun showRoutesBottomSheet(documents: List<com.google.firebase.firestore.DocumentSnapshot>) {
        val bottomSheetDialog = BottomSheetDialog(requireContext())
        val sheetView = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(0, 16, 0, 32)
        }

        val titleTv = TextView(requireContext()).apply {
            text = userCity
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.BLACK)
            setPadding(16, 16, 16, 16)
        }
        sheetView.addView(titleTv)

        val scrollView = ScrollView(requireContext())
        val scrollContent = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
        }

        for (doc in documents) {
            val id = doc.id
            val name = doc.getString("name") ?: "Trasa"
            val distance = doc.getDouble("distance") ?: 0.0
            val startLat = doc.getDouble("startLat") ?: continue
            val startLng = doc.getDouble("startLng") ?: continue
            val endLat = doc.getDouble("endLat") ?: continue
            val endLng = doc.getDouble("endLng") ?: continue
            val waypoint = doc.getString("waypoint") ?: ""

            val isLoop = startLat == endLat && startLng == endLng
            val typeText = if (isLoop) "Petla" else "Standard"

            val itemView = layoutInflater.inflate(R.layout.item_route, scrollContent, false)
            val tvName = itemView.findViewById<TextView>(R.id.tvRouteName)
            val tvDetails = itemView.findViewById<TextView>(R.id.tvRouteDetails)
            val btnShow = itemView.findViewById<Button>(R.id.btnSelectRoute)

            tvName.text = name
            tvDetails.text = "$distance km | $typeText"

            btnShow.setOnClickListener {
                bottomSheetDialog.dismiss()
                viewModel.currentRouteId = id
                viewModel.currentRouteName = name

                // Rysujemy linię na mapie
                fetchAndDrawRouteFromGoogle(name, startLat, startLng, endLat, endLng, waypoint)

                // NOWOŚĆ: Przekazujemy dystans i dokładne współrzędne do AI!
                viewModel.generateRouteDescriptionWithAi(name, userCity, distance, startLat, startLng)
            }
            scrollContent.addView(itemView)
        }

        scrollView.addView(scrollContent)
        sheetView.addView(scrollView)

        bottomSheetDialog.setContentView(sheetView)
        bottomSheetDialog.show()
    }

    private fun showFavoritesBottomSheet(documents: List<com.google.firebase.firestore.DocumentSnapshot>) {
        val bottomSheetDialog = BottomSheetDialog(requireContext())

        val sheetView = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(0, 16, 0, 32)
        }

        val titleTv = TextView(requireContext()).apply {
            text = "Twoje Ulubione Trasy"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.BLACK)
            setPadding(16, 16, 16, 16)
        }
        sheetView.addView(titleTv)

        val scrollView = ScrollView(requireContext())
        val scrollContent = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
        }

        if (documents.isEmpty()) {
            val emptyTv = TextView(requireContext()).apply {
                text = "Brak zapisanych tras."
                setPadding(16, 16, 16, 16)
            }
            scrollContent.addView(emptyTv)
        } else {
            for (doc in documents) {
                val routeName = doc.getString("routeName") ?: "Trasa"

                val itemView = layoutInflater.inflate(R.layout.item_route, scrollContent, false)
                val tvName = itemView.findViewById<TextView>(R.id.tvRouteName)
                val tvDetails = itemView.findViewById<TextView>(R.id.tvRouteDetails)
                val btnShow = itemView.findViewById<Button>(R.id.btnSelectRoute)

                tvName.text = routeName
                tvDetails.text = "Zapisano w chmurze"

                btnShow.text = "Usuń"
                btnShow.setTextColor(Color.RED)

                btnShow.setOnClickListener {
                    viewModel.deleteRouteFromFavorites(doc.id) {
                        bottomSheetDialog.dismiss()
                    }
                }
                scrollContent.addView(itemView)
            }
        }

        scrollView.addView(scrollContent)
        sheetView.addView(scrollView)

        bottomSheetDialog.setContentView(sheetView)
        bottomSheetDialog.show()
    }


    /**
     * ALGORYTM GOOGLE POLYLINE ENCODING
     * Odkodowuje skompresowany ciąg znaków ASCII (zwracany przez API Google)
     * z powrotem na fizyczną listę współrzędnych GPS (LatLng) używając operacji bitowych.
     */
    private fun decodePolyline(encoded: String): List<LatLng> {
        val poly = ArrayList<LatLng>()
        var index = 0
        val len = encoded.length
        var lat = 0
        var lng = 0

        while (index < len) {
            var b: Int
            var shift = 0
            var result = 0
            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlat = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lat += dlat

            shift = 0
            result = 0
            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlng = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lng += dlng

            val p = LatLng(lat.toDouble() / 1E5, lng.toDouble() / 1E5)
            poly.add(p)
        }
        return poly
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}