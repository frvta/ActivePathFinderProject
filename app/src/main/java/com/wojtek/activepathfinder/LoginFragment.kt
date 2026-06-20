package com.wojtek.activepathfinder

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.wojtek.activepathfinder.databinding.FragmentLoginBinding
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth

class LoginFragment : Fragment() {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Inicjalizacja Firebase Auth
        val auth = FirebaseAuth.getInstance()

        // Obsługa przycisku Logowania
        binding.btnLogin.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()

            // Walidacja lokalna
            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(context, "Wypełnij wszystkie pola!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            //  Logowanie w Firebase, Funkcja wykonuje żądanie HTTP do chmury Firebase
            auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        // Dane są poprawne
                        Toast.makeText(context, "Zalogowano pomyślnie!", Toast.LENGTH_SHORT).show()

                        // Przejście do ekranu mapy
                        findNavController().navigate(R.id.action_login_to_map)
                    } else {
                        // Błąd (np. złe hasło, użytkownik nie istnieje)
                        Toast.makeText(context, "Błąd logowania: ${task.exception?.message}", Toast.LENGTH_LONG).show()
                    }
                }
        }

        // Obsługa przycisku przejścia do Rejestracji
        binding.btnRegister.setOnClickListener {
            findNavController().navigate(R.id.action_login_to_register)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}