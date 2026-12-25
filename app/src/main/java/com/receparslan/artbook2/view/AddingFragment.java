package com.receparslan.artbook2.view;

import static android.Manifest.permission.READ_EXTERNAL_STORAGE;
import static android.app.Activity.RESULT_OK;
import static android.content.Context.MODE_PRIVATE;

import android.annotation.SuppressLint;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavDirections;
import androidx.navigation.Navigation;

import com.google.android.material.snackbar.Snackbar;
import com.receparslan.artbook2.R;
import com.receparslan.artbook2.databinding.FragmentAddingBinding;
import com.receparslan.artbook2.model.Art;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;


public class AddingFragment extends Fragment {

    FragmentAddingBinding binding; // View binding

    private Art art; // New art

    private Uri selectedImageUri; // Selected image, kept when the screen rotates

    // ActivityResultLauncher for system Photo Picker (API 33+) or visual media picking without storage permission
    private final ActivityResultLauncher<PickVisualMediaRequest> pickMediaLauncher = registerForActivityResult(
            new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null)
                    showSelectedImage(uri);
            }
    );

    // Legacy gallery launcher for image selection
    private final ActivityResultLauncher<Intent> legacyGalleryLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
        if (result.getResultCode() == RESULT_OK && result.getData() != null && result.getData().getData() != null)
            showSelectedImage(result.getData().getData());
    });

    // Request permission launcher
    private final ActivityResultLauncher<String> requestPermissionLauncher = registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
        // Check the permission
        if (isGranted) {
            // Permission granted and open the gallery
            Intent intentToGallery = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            legacyGalleryLauncher.launch(intentToGallery);
        } else {
            // Permission denied and show a toast message
            Toast.makeText(binding.getRoot().getContext(), "Permission needed to access the gallery", Toast.LENGTH_SHORT).show();
        }
    });

    public AddingFragment() {
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        // Inflate the layout for this fragment
        ViewGroup viewGroup = (ViewGroup) inflater.inflate(R.layout.fragment_adding, container, false);

        binding = FragmentAddingBinding.bind(viewGroup); // Initialize view binding

        return viewGroup;
    }

    // The saved image is at most 300 pixels, so a background thread is not used
    @SuppressLint("ThreadConstraint")
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        String key;
        int artID;

        art = new Art(); // Initialize the new art

        if (getArguments() != null) {
            key = AddingFragmentArgs.fromBundle(getArguments()).getKey();
            artID = AddingFragmentArgs.fromBundle(getArguments()).getArtID();
        } else {
            key = "add";
            artID = -1;
        }

        // Set the art details when the edit button is clicked
        if (key.equals("edit")) {
            try (SQLiteDatabase database = view.getContext().openOrCreateDatabase("Arts", MODE_PRIVATE, null);
                 Cursor cursor = database.rawQuery("SELECT * FROM arts WHERE id = ? ", new String[]{String.valueOf(artID)})) {

                // Get the indexes
                int artNameIdx = cursor.getColumnIndex("name");
                int artistNameIdx = cursor.getColumnIndex("artist");
                int dateIdx = cursor.getColumnIndex("date");
                int imageIdx = cursor.getColumnIndex("image");

                // Set the art details
                if (cursor.moveToNext()) {
                    art.setId(artID);
                    art.setName(cursor.getString(artNameIdx));
                    art.setArtistName(cursor.getString(artistNameIdx));
                    art.setDate(cursor.getString(dateIdx));
                    art.setImage(BitmapFactory.decodeByteArray(cursor.getBlob(imageIdx), 0, cursor.getBlob(imageIdx).length));

                    binding.artNameEditText.setText(art.getName());
                    binding.artistEditText.setText(art.getArtistName());
                    binding.artTimeEditText.setText(art.getDate());
                    binding.artImageView.setImageBitmap(art.getImage());
                } else {
                    showMessage(R.string.art_load_failed);
                    binding.saveButton.setEnabled(false);
                }
            } catch (Exception e) {
                showMessage(R.string.art_load_failed);
                binding.saveButton.setEnabled(false);
            }
        }

        // Show the selected image again after the screen rotates
        if (savedInstanceState != null && savedInstanceState.getString("selectedImageUri") != null)
            showSelectedImage(Uri.parse(savedInstanceState.getString("selectedImageUri")));

        // Open the gallery when the art image is clicked and the permission is granted
        binding.artImageView.setOnClickListener(v -> {
            // Check the sdk version for permission
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                pickMediaLauncher.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build());
            else
                requestPermission(v);

        });

        final String finalKey = key; // Final key for lambda expression

        // Save the art to the database and go back to the home page when the save button is clicked
        binding.saveButton.setOnClickListener(v -> {
            // Ignore the second click of a double tap
            if (!v.isEnabled())
                return;

            // Set the art properties from the inputs
            art.setName(binding.artNameEditText.getText().toString().trim());
            art.setArtistName(binding.artistEditText.getText().toString());
            art.setDate(binding.artTimeEditText.getText().toString());

            // Check the name is entered and the image is selected
            if (art.getName().isEmpty()) {
                showMessage(R.string.enter_art_name);
                return;
            }
            if (art.getImage() == null) {
                showMessage(R.string.select_image_first);
                return;
            }

            v.setEnabled(false);

            // Make the selected image smaller and compress it for the database
            ByteArrayOutputStream compressedImage = new ByteArrayOutputStream();
            Bitmap smallerImage = makeSmallerImage(art.getImage(), 300);
            smallerImage.compress(Bitmap.CompressFormat.PNG, 50, compressedImage);

            String query; // Query for database

            // Set the query for the database
            if (finalKey.equals("edit"))
                query = "UPDATE  arts SET name = ?, artist = ?, date = ?, image = ? WHERE id = ?";
            else
                query = "INSERT INTO arts (name, artist, date, image) VALUES (?,?,?,?)";

            // Save the art to the database
            boolean isSaved;
            try (SQLiteDatabase database = view.getContext().openOrCreateDatabase("Arts", MODE_PRIVATE, null);
                 SQLiteStatement sqLiteStatement = database.compileStatement(query)) {
                sqLiteStatement.bindString(1, art.getName());
                sqLiteStatement.bindString(2, art.getArtistName());
                sqLiteStatement.bindString(3, art.getDate());
                sqLiteStatement.bindBlob(4, compressedImage.toByteArray());
                if (finalKey.equals("edit")) {
                    sqLiteStatement.bindLong(5, art.getId());
                    isSaved = sqLiteStatement.executeUpdateDelete() > 0;
                } else
                    isSaved = sqLiteStatement.executeInsert() != -1;
            } catch (Exception e) {
                isSaved = false;
            }

            // Stay on this screen if the art could not be saved
            if (!isSaved) {
                showMessage(R.string.save_failed);
                v.setEnabled(true);
                return;
            }

            // Go back to the home page
            NavDirections action = AddingFragmentDirections.actionAddingFragmentToShowFragment();
            Navigation.findNavController(v).navigate(action);
        });
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (selectedImageUri != null)
            outState.putString("selectedImageUri", selectedImageUri.toString());
    }

    // Show a short message
    private void showMessage(int message) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
    }

    // Show the image selected from the gallery
    // It is opened in a smaller size, so a background thread is not used
    @SuppressLint("ThreadConstraint")
    private void showSelectedImage(Uri uri) {
        try {
            art.setImage(decodeImage(uri));
            binding.artImageView.setImageBitmap(art.getImage());
            selectedImageUri = uri;
        } catch (Exception e) {
            showMessage(R.string.image_load_failed);
        }
    }

    // Open the image in a smaller size, because very large photos crash the app
    private Bitmap decodeImage(Uri uri) throws IOException {
        ContentResolver contentResolver = requireContext().getContentResolver();

        // Check the sdk version for ImageDecoder
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.Source source = ImageDecoder.createSource(contentResolver, uri);
            return ImageDecoder.decodeBitmap(source, (decoder, info, s) ->
                    decoder.setTargetSampleSize(getSampleSize(info.getSize().getWidth(), info.getSize().getHeight())));
        }

        // Read only the size of the image first
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream inputStream = contentResolver.openInputStream(uri)) {
            BitmapFactory.decodeStream(inputStream, null, options);
        }

        options.inSampleSize = getSampleSize(options.outWidth, options.outHeight);
        options.inJustDecodeBounds = false;
        try (InputStream inputStream = contentResolver.openInputStream(uri)) {
            Bitmap image = BitmapFactory.decodeStream(inputStream, null, options);
            if (image == null)
                throw new IOException("The image could not be decoded");
            return image;
        }
    }

    // Find how many times the image should be made smaller
    private int getSampleSize(int width, int height) {
        return Math.max(1, Math.max(width, height) / 1024);
    }

    // Request permission
    public void requestPermission(View view) {
        // Check the permission
        if (ContextCompat.checkSelfPermission(view.getContext(), READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
            // Permission granted
            Intent intentToGallery = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            legacyGalleryLauncher.launch(intentToGallery);
        } else if (getActivity() != null && ActivityCompat.shouldShowRequestPermissionRationale(getActivity(), READ_EXTERNAL_STORAGE)) {
            // Permission denied
            Snackbar.make(view, "Permission needed to access the gallery", Snackbar.LENGTH_INDEFINITE).setAction("Allow", v -> requestPermissionLauncher.launch(READ_EXTERNAL_STORAGE)).show();
        } else {
            // Request permission
            requestPermissionLauncher.launch(READ_EXTERNAL_STORAGE);
        }
    }

    // Make the image smaller
    public Bitmap makeSmallerImage(@NonNull Bitmap image, int maximumSize) {
        int width = image.getWidth(); // Image width
        int height = image.getHeight(); // Image height
        float bitmapRatio = (float) width / (float) height; // Image ratio

        // Check the image orientation
        if (bitmapRatio > 1) {
            //Landscape Image
            width = maximumSize;
            height = (int) (width / bitmapRatio);
        } else {
            //Portrait Image
            height = maximumSize;
            width = (int) (height * bitmapRatio);
        }
        // A very thin image must be at least 1 pixel wide and high
        return Bitmap.createScaledBitmap(image, Math.max(1, width), Math.max(1, height), true);
    }
}