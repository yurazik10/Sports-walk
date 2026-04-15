<?php
require_once __DIR__ . '/vendor/autoload.php';

echo "Автозагрузка работает!<br>";

// Проверяем Яндекс
if (class_exists('Tigusigalpa\YandexID\YandexIdClient')) {
    echo "✓ Библиотека Яндекс ID загружена<br>";
} else {
    echo "✗ Ошибка загрузки Яндекс ID<br>";
}

// Проверяем Guzzle
if (class_exists('GuzzleHttp\Client')) {
    echo "✓ Guzzle HTTP Client загружен<br>";
} else {
    echo "✗ Ошибка загрузки Guzzle<br>";
}

// Проверяем PDO MySQL
if (extension_loaded('pdo_mysql')) {
    echo "✓ PDO MySQL доступен<br>";
} else {
    echo "✗ PDO MySQL не установлен<br>";
}

// Проверяем JSON
if (extension_loaded('json')) {
    echo "✓ JSON доступен<br>";
} else {
    echo "✗ JSON не установлен<br>";
}
?>