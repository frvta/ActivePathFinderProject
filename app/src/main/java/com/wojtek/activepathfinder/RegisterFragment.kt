package com.wojtek.activepathfinder

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.wojtek.activepathfinder.databinding.FragmentRegisterBinding

class RegisterFragment : Fragment() {

    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Pobranie instancji Firebase Authentication
        val auth = FirebaseAuth.getInstance()
        // Podpięcie logiki pod przycisk rejestracji
        binding.btnDoRegister.setOnClickListener {
            // Pobranie tekstu wpisanego przez użytkownika i usunięcie białych znaków [trim]
            val email = binding.etRegisterEmail.text.toString().trim()
            val password = binding.etRegisterPassword.text.toString().trim()
            val passwordRepeat = binding.etRegisterPasswordRepeat.text.toString().trim()

            if (email.isEmpty() || password.isEmpty() || passwordRepeat.isEmpty()) {
                Toast.makeText(context, "Wypełnij wszystkie pola!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (password.length < 6) {
                Toast.makeText(context, "Hasło musi mieć minimum 6 znaków!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (password != passwordRepeat) {
                Toast.makeText(context, "Hasła nie są identyczne!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            // Wywołanie metody tworzącej użytkownika
            auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        Toast.makeText(context, "Konto stworzone pomyślnie!", Toast.LENGTH_SHORT).show()
                        // Przekierowanie zarejestrowanego użytkownika na główny ekran [fragment mapy]
                        findNavController().navigate(R.id.action_registerFragment_to_mapFragment)
                    } else {
                        Toast.makeText(context, "Błąd: ${task.exception?.message}", Toast.LENGTH_LONG).show()
                    }
                }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}