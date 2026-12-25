cp ../../build/gettext/translations.pot in/translations.pot

docker build -t kobytelauncher/deduplicatetranslations .
IMAGE_ID=`docker create -t kobytelauncher/deduplicatetranslations .`

docker cp ${IMAGE_ID}:/deduplicateTranslations/out/translations.pot ./out/translations.pot
